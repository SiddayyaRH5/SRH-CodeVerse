package com.srhcodeverse.harness;

import com.srhcodeverse.backend.jobs.entity.EmploymentType;
import com.srhcodeverse.backend.jobs.entity.JobIngestionRun;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.entity.WorkArrangement;
import com.srhcodeverse.backend.jobs.service.IngestionLeaseHeartbeat;
import com.srhcodeverse.backend.jobs.service.JobIngestionLockService;
import com.srhcodeverse.backend.jobs.service.JobIngestionService;
import com.srhcodeverse.backend.jobs.service.JobIngestionWriteService;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Entry point of one independent participant JVM. Each invocation is a separate
 * OS process with its own Spring context, Hikari pool and heartbeat executor.
 *
 * <p>Modes are selected with {@code --harness.mode=...}; all coordination happens
 * through the MySQL barrier table, never through in-JVM state.</p>
 */
public final class HarnessWorker {

    private HarnessWorker() {
    }

    public static void main(String[] args) {
        ConfigurableApplicationContext context = null;
        String process = "unknown";
        try {
            SpringApplicationBuilder builder = new SpringApplicationBuilder(HarnessApplication.class)
                    .web(WebApplicationType.NONE);
            context = builder.run(args);
            Environment env = context.getEnvironment();
            process = env.getProperty("harness.process", "A");
            HarnessSignals signals = context.getBean(HarnessSignals.class);

            signals.put("pid." + process, String.valueOf(ProcessHandle.current().pid()));
            signals.put("jvm." + process, System.getProperty("java.vm.name") + "/"
                    + System.getProperty("java.version"));
            signals.put("ready." + process, "1");

            String mode = env.getProperty("harness.mode", "init");
            switch (mode) {
                case "init" -> runInit(context, process);
                case "race" -> runRace(context, process,
                        Integer.parseInt(env.getProperty("harness.rounds", "6")),
                        env.getProperty("harness.lock-prefix", "race"));
                case "holder" -> runHolder(context, process);
                case "contender" -> runContender(context, process,
                        Long.parseLong(env.getProperty("harness.timeout-ms", "60000")),
                        env.getProperty("harness.write-key", "harness-write"));
                case "stale-holder" -> runStaleHolder(context, process,
                        env.getProperty("harness.write-key", "harness-stale"));
                case "shutdown" -> runGracefulShutdown(context, process);
                default -> throw new IllegalArgumentException("unknown harness mode: " + mode);
            }
        } catch (Throwable failure) {
            System.out.println("HARNESS-ERROR process=" + process + " error="
                    + failure.getClass().getName() + ":" + failure.getMessage());
            failure.printStackTrace(System.out);
            if (context != null) {
                try {
                    context.close();
                } catch (RuntimeException ignored) {
                    // best effort
                }
            }
            System.exit(2);
        }
        if (context != null) {
            context.close();
        }
    }

    // ------------------------------------------------------------------ init

    private static void runInit(ConfigurableApplicationContext context, String process) {
        HarnessSignals signals = context.getBean(HarnessSignals.class);
        Environment env = context.getEnvironment();
        DataSource dataSource = context.getBean(DataSource.class);
        String poolMax = "unknown";
        String poolName = "unknown";
        if (dataSource instanceof HikariDataSource hikari) {
            poolMax = String.valueOf(hikari.getMaximumPoolSize());
            poolName = hikari.getPoolName();
        }
        signals.put("meta.poolMax", poolMax);
        signals.put("meta.poolName", poolName);
        signals.put("meta.lease", env.getProperty("job.ingestion.lock.lease", "PT15M"));
        signals.put("meta.heartbeat", env.getProperty("job.ingestion.lock.heartbeat", "PT5M"));
        signals.put("meta.retry", env.getProperty("job.ingestion.lock.heartbeat-retry-delay", "PT10S"));
        signals.put("meta.ddl", env.getProperty("spring.jpa.hibernate.ddl-auto", "update"));
        System.out.println("HARNESS-INIT poolMax=" + poolMax + " poolName=" + poolName
                + " jdbcUrl=" + env.getProperty("spring.datasource.url"));
    }

    // ------------------------------------------------------------------ race

    private static void runRace(ConfigurableApplicationContext context, String process,
                                int rounds, String lockPrefix) throws Exception {
        HarnessSignals signals = context.getBean(HarnessSignals.class);
        JobIngestionLockService lock = context.getBean(JobIngestionLockService.class);
        JobIngestionWriteService write = context.getBean(JobIngestionWriteService.class);

        for (int round = 1; round <= rounds; round++) {
            final int roundId = round;
            require(signals.awaitIntAtLeast("gate.race", roundId, 180_000L),
                    "race gate " + roundId + " was never opened");
            String lockName = lockPrefix + "-" + roundId;
            Optional<String> won = lock.acquire(lockName);
            String ownOwner = won.orElse("loser-" + UUID.randomUUID());
            signals.put("result." + process + "." + roundId,
                    won.isPresent() ? "ACQUIRED:" + ownOwner : "DENIED");
            signals.put("observed." + process + "." + roundId,
                    signals.queryString("select owner_id from job_ingestion_locks where lock_name = ?", lockName));

            if (won.isPresent()) {
                signals.put("renew." + process + "." + roundId, String.valueOf(lock.renew(lockName, ownOwner)));
            } else {
                Optional<String> retake = lock.acquire(lockName);
                signals.put("takeover." + process + "." + roundId,
                        retake.isPresent() ? "ACQUIRED:" + retake.get() : "DENIED");
                signals.put("renew." + process + "." + roundId, String.valueOf(lock.renew(lockName, ownOwner)));
                try {
                    write.persistJob(ownOwner, "race-loser-" + roundId + "-" + process,
                            () -> posting("race-loser-" + roundId + "-" + process), job -> false);
                    signals.put("protectedWrite." + process + "." + roundId, "ALLOWED");
                } catch (RuntimeException rejected) {
                    signals.put("protectedWrite." + process + "." + roundId,
                            "REJECTED:" + rejected.getClass().getSimpleName());
                }
                retake.ifPresent(owner -> lock.release(lockName, owner));
            }

            require(signals.awaitIntAtLeast("release.race", roundId, 180_000L),
                    "release gate " + roundId + " was never opened");
            if (won.isPresent()) {
                lock.release(lockName, ownOwner);
            }
            signals.put("done." + process + "." + roundId, "1");
        }
        System.out.println("HARNESS-RACE-COMPLETE process=" + process + " rounds=" + rounds);
    }

    // ---------------------------------------------------------------- holder

    private static void runHolder(ConfigurableApplicationContext context, String process) {
        HarnessSignals signals = context.getBean(HarnessSignals.class);
        JobIngestionService ingestion = context.getBean(JobIngestionService.class);
        reportPool(context, signals, process);
        try {
            Map<String, Object> summary = ingestion.runIngestion("HARNESS");
            signals.put("run.status." + process, String.valueOf(summary.get("status")));
            System.out.println("HARNESS-HOLDER-COMPLETE process=" + process + " status=" + summary.get("status"));
        } catch (RuntimeException failure) {
            signals.put("run.failed." + process, failure.getClass().getSimpleName() + ":" + failure.getMessage());
            throw failure;
        }
    }

    // ------------------------------------------------------------- contender

    private static void runContender(ConfigurableApplicationContext context, String process,
                                     long timeoutMillis, String writeKey) throws Exception {
        HarnessSignals signals = context.getBean(HarnessSignals.class);
        JobIngestionLockService lock = context.getBean(JobIngestionLockService.class);
        JobIngestionWriteService write = context.getBean(JobIngestionWriteService.class);
        reportPool(context, signals, process);

        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        int denied = 0;
        while (System.nanoTime() < deadline) {
            Optional<String> won = lock.acquire(JobIngestionLockService.INGESTION_LOCK);
            if (won.isPresent()) {
                String owner = won.get();
                signals.put("tookover." + process, owner);
                signals.put("tookover.at." + process, String.valueOf(System.currentTimeMillis()));
                signals.put("contender.denied." + process, String.valueOf(denied));
                try {
                    write.persistJob(owner, writeKey, () -> posting(writeKey), job -> false);
                    signals.put("wrote." + process, writeKey);
                } finally {
                    lock.release(JobIngestionLockService.INGESTION_LOCK, owner);
                    signals.put("released." + process, "1");
                }
                System.out.println("HARNESS-CONTENDER-TOOK-OVER process=" + process
                        + " owner=" + owner + " deniedAttempts=" + denied);
                return;
            }
            denied++;
            signals.put("denied." + process, String.valueOf(denied));
            Thread.sleep(150L);
        }
        signals.put("tookover." + process, "TIMEOUT");
        throw new IllegalStateException("contender timed out after " + timeoutMillis + "ms, denials=" + denied);
    }

    // ---------------------------------------------------------- stale holder

    private static void runStaleHolder(ConfigurableApplicationContext context, String process,
                                       String writeKey) throws Exception {
        HarnessSignals signals = context.getBean(HarnessSignals.class);
        JobIngestionLockService lock = context.getBean(JobIngestionLockService.class);
        JobIngestionWriteService write = context.getBean(JobIngestionWriteService.class);
        IngestionLeaseHeartbeat heartbeat = context.getBean(IngestionLeaseHeartbeat.class);

        String owner = lock.acquire(JobIngestionLockService.INGESTION_LOCK)
                .orElseThrow(() -> new IllegalStateException("stale holder could not acquire the lock"));
        heartbeat.start(owner);
        JobIngestionRun run = write.startRun(owner, "HARNESS-STALE");
        signals.put("held." + process, owner);
        signals.put("runId." + process, String.valueOf(run.getId()));
        System.out.println("HARNESS-STALE-HELD process=" + process + " owner=" + owner + " runId=" + run.getId());

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (!heartbeat.isOwnershipLost() && System.nanoTime() < deadline) {
            Thread.sleep(50L);
        }
        signals.put("ownershipLost." + process, String.valueOf(heartbeat.isOwnershipLost()));
        signals.put("failureReason." + process, heartbeat.failureReason());

        require(signals.awaitValue("stale.go", "1", 60_000L), "stale.go gate never opened");

        try {
            heartbeat.assertOwner();
            signals.put("assertOwner." + process, "NO_THROW");
        } catch (RuntimeException ex) {
            signals.put("assertOwner." + process, "THREW:" + ex.getClass().getSimpleName());
        }

        signals.put("renew.afterTakeover." + process, String.valueOf(lock.renew(
                JobIngestionLockService.INGESTION_LOCK, owner)));

        try {
            write.persistJob(owner, writeKey, () -> posting(writeKey), job -> false);
            signals.put("protectedWrite." + process, "ALLOWED");
        } catch (RuntimeException rejected) {
            signals.put("protectedWrite." + process, "REJECTED:" + rejected.getClass().getSimpleName());
        }

        try {
            write.completeRun(owner, run.getId(),
                    new JobIngestionWriteService.RunCompletion("SUCCESS", 1, 1, 0, 0, "[]"));
            signals.put("finalize." + process, "ALLOWED");
        } catch (RuntimeException rejected) {
            signals.put("finalize." + process, "REJECTED:" + rejected.getClass().getSimpleName());
        }

        heartbeat.close();
        signals.put("stale.done." + process, "1");
        System.out.println("HARNESS-STALE-COMPLETE process=" + process + " ownershipLost="
                + heartbeat.isOwnershipLost() + " reason=" + heartbeat.failureReason());
    }

    // ---------------------------------------------------------------- graceful

    private static void runGracefulShutdown(ConfigurableApplicationContext context, String process)
            throws Exception {
        HarnessSignals signals = context.getBean(HarnessSignals.class);
        JobIngestionLockService lock = context.getBean(JobIngestionLockService.class);
        IngestionLeaseHeartbeat heartbeat = context.getBean(IngestionLeaseHeartbeat.class);

        String owner = lock.acquire(JobIngestionLockService.INGESTION_LOCK)
                .orElseThrow(() -> new IllegalStateException("shutdown holder could not acquire the lock"));
        heartbeat.start(owner);
        reportPool(context, signals, process);
        signals.put("held." + process, owner);
        signals.put("threads.before." + process, String.valueOf(heartbeatThreads()));
        System.out.println("HARNESS-SHUTDOWN-HELD process=" + process + " owner=" + owner
                + " heartbeatThreads=" + heartbeatThreads());

        require(signals.awaitValue("shutdown.go", "1", 120_000L), "shutdown.go gate never opened");

        long closedAt = System.currentTimeMillis();
        heartbeat.close();
        signals.put("phase.closed." + process, String.valueOf(closedAt));
        signals.put("closed." + process, "1");

        long releasedAt = System.currentTimeMillis();
        lock.release(JobIngestionLockService.INGESTION_LOCK, owner);
        signals.put("phase.released." + process, String.valueOf(releasedAt));
        signals.put("released." + process, "1");

        signals.put("renewAfterRelease." + process, String.valueOf(
                lock.renew(JobIngestionLockService.INGESTION_LOCK, owner)));

        // The @PreDestroy path also stops the executor; invoke it explicitly so the
        // test can observe thread termination while the JVM is still alive.
        heartbeat.shutdown();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (heartbeatThreads() > 0 && System.nanoTime() < deadline) {
            Thread.sleep(50L);
        }
        signals.put("threads.after." + process, String.valueOf(heartbeatThreads()));
        signals.put("shutdown.complete." + process, "1");
        System.out.println("HARNESS-SHUTDOWN-COMPLETE process=" + process
                + " heartbeatThreadsAfter=" + heartbeatThreads()
                + " closedAt=" + closedAt + " releasedAt=" + releasedAt);
    }

    // ---------------------------------------------------------------- helpers

    private static void reportPool(ConfigurableApplicationContext context,
                                   HarnessSignals signals, String process) {
        DataSource dataSource = context.getBean(DataSource.class);
        if (dataSource instanceof HikariDataSource hikari) {
            signals.put("hikari.max." + process, String.valueOf(hikari.getMaximumPoolSize()));
            signals.put("hikari.connectionTimeout." + process,
                    String.valueOf(hikari.getConnectionTimeout()));
        }
    }

    static long heartbeatThreads() {
        return Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> thread.isAlive()
                        && "job-ingestion-lease-heartbeat".equals(thread.getName()))
                .count();
    }

    static JobPosting posting(String dedupeKey) {
        LocalDateTime now = LocalDateTime.now();
        String url = "https://harness.example.test/" + dedupeKey + "-" + UUID.randomUUID();
        return JobPosting.builder()
                .title("Harness posting " + dedupeKey)
                .companyName("Harness Co")
                .description("Controlled posting written by the two-process harness")
                .employmentType(EmploymentType.FULL_TIME)
                .workArrangement(WorkArrangement.ON_SITE)
                .location("Bengaluru")
                .status(JobStatus.PUBLISHED)
                .createdAt(now)
                .publishedAt(now)
                .sourceName("harness")
                .sourceUrl(url)
                .canonicalUrl(url)
                .dedupeKey(dedupeKey)
                .discoveredAt(now)
                .expiresAt(now.plus(Duration.ofDays(14)))
                .build();
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
