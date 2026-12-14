package com.srhcodeverse.backend.jobs.multiprocess;

import com.srhcodeverse.backend.jobs.service.JobIngestionLockService;
import com.srhcodeverse.harness.HarnessWorker;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phase 6C-18: verifies the distributed ingestion lock with two genuinely
 * independent OS processes (separate JVMs, Spring contexts, Hikari pools and
 * heartbeat schedulers) sharing one disposable MySQL 8.4 database.
 *
 * <p>The test JVM is only a controller: it starts the child JVMs, publishes
 * barrier gates through MySQL, inspects the live lock rows and asserts on the
 * signals the children recorded. It never shares an object graph with them.</p>
 */
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisabledIfSystemProperty(named = "harness.skip.multiprocess", matches = "true")
class MultiProcessLockVerificationTest {

    private static final String LOCK = JobIngestionLockService.INGESTION_LOCK;
    private static final long CHILD_TIMEOUT_SECONDS = 180;

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("srh_multiprocess")
            .withUsername("test")
            .withPassword("test");

    private static Path artifacts;
    private static String javaBin;
    private static String classpath;
    private static Connection control;
    private static final List<Child> STARTED = new ArrayList<>();

    // ------------------------------------------------------------- lifecycle

    @BeforeAll
    static void startHarness() throws Exception {
        assertTrue(MYSQL.isRunning(), "MySQL container must be running");
        artifacts = Path.of("target", "multiprocess-artifacts");
        Files.createDirectories(artifacts);
        javaBin = Path.of(System.getProperty("java.home"), "bin",
                isWindows() ? "java.exe" : "java").toString();
        classpath = System.getProperty("surefire.test.class.path");
        if (classpath == null || classpath.isBlank()) {
            classpath = System.getProperty("java.class.path");
        }
        assertNotNull(classpath, "child JVM classpath must be resolvable");

        control = connect();
        execute("create table if not exists harness_signals ("
                + "signal_key varchar(160) not null primary key, "
                + "signal_value varchar(1000) not null, "
                + "updated_at datetime(6) not null)");

        Child init = start("init", "INIT", List.of("--harness.mode=init"), "update");
        int exit = waitForExit(init, Duration.ofSeconds(CHILD_TIMEOUT_SECONDS));
        assertEquals(0, exit, "schema init child failed\n" + tail(init.log()));

        System.out.println("PHASE18-METADATA mysqlVersion="
                + queryString("select version()")
                + " engine=" + queryString("select engine from information_schema.tables "
                        + "where table_schema = database() and table_name = 'job_ingestion_locks'")
                + " transactionIsolation=" + queryString("select @@transaction_isolation")
                + " innodbLockWaitTimeout=" + queryString("select @@innodb_lock_wait_timeout")
                + " hikariMaxPoolPerProcess=" + signal("meta.poolMax")
                + " hikariPoolName=" + signal("meta.poolName")
                + " lease=" + signal("meta.lease")
                + " heartbeat=" + signal("meta.heartbeat")
                + " retryDelay=" + signal("meta.retry"));
    }

    @AfterAll
    static void stopHarness() throws Exception {
        killAll();
        if (control != null) {
            control.close();
        }
    }

    @BeforeEach
    void resetState() throws Exception {
        killAll();
        execute("delete from job_postings");
        execute("delete from job_ingestion_runs");
        execute("delete from job_ingestion_locks");
        execute("delete from harness_signals");
    }

    @AfterEach
    void stopChildren() throws Exception {
        killAll();
    }

    // ------------------------------------------------------------ acquisition

    @Test
    @Order(1)
    void twoIndependentJvmsRaceForTheLockAndOnlyOneWinsEachRound() throws Exception {
        int rounds = 6;
        String prefix = "race-" + UUID.randomUUID();

        Child first = start("race-A", "A",
                List.of("--harness.mode=race", "--harness.rounds=" + rounds,
                        "--harness.lock-prefix=" + prefix),
                null);
        Child second = start("race-B", "B",
                List.of("--harness.mode=race", "--harness.rounds=" + rounds,
                        "--harness.lock-prefix=" + prefix),
                null);

        awaitSignal("ready.A", Duration.ofSeconds(CHILD_TIMEOUT_SECONDS));
        awaitSignal("ready.B", Duration.ofSeconds(CHILD_TIMEOUT_SECONDS));

        assertTrue(first.process().isAlive(), "Process A must be alive");
        assertTrue(second.process().isAlive(), "Process B must be alive");
        assertNotEquals(first.pid(), second.pid(), "Two distinct OS processes are required");
        assertEquals(String.valueOf(first.pid()), signal("pid.A"),
                "Process A must report its own OS pid");
        assertEquals(String.valueOf(second.pid()), signal("pid.B"),
                "Process B must report its own OS pid");
        System.out.println("PHASE18-RACE pids=" + first.pid() + "," + second.pid()
                + " jvms=" + signal("jvm.A") + " / " + signal("jvm.B"));

        for (int round = 1; round <= rounds; round++) {
            execute("insert into harness_signals (signal_key, signal_value, updated_at) values "
                    + "('gate.race', ?, localtimestamp(6)) on duplicate key update "
                    + "signal_value = values(signal_value), updated_at = localtimestamp(6)",
                    String.valueOf(round));

            String resultA = awaitValue("result.A." + round, Duration.ofSeconds(60));
            String resultB = awaitValue("result.B." + round, Duration.ofSeconds(60));
            String winner = resultA.startsWith("ACQUIRED:") ? "A"
                    : resultB.startsWith("ACQUIRED:") ? "B" : null;
            String loser = "A".equals(winner) ? "B" : "A";
            assertNotNull(winner, "Exactly one process must acquire round " + round
                    + ": A=" + resultA + " B=" + resultB);
            assertTrue(resultA.startsWith("ACQUIRED:") ^ resultB.startsWith("ACQUIRED:"),
                    "Both processes acquired the same lock in round " + round
                            + ": A=" + resultA + " B=" + resultB);

            String lockName = prefix + "-" + round;
            String winnerOwner = winner.equals("A")
                    ? resultA.substring("ACQUIRED:".length())
                    : resultB.substring("ACQUIRED:".length());
            String dbOwner = queryString(
                    "select owner_id from job_ingestion_locks where lock_name = ?", lockName);
            awaitSignal("observed.A." + round, Duration.ofSeconds(30));
            awaitSignal("observed.B." + round, Duration.ofSeconds(30));
            awaitSignal("renew." + winner + "." + round, Duration.ofSeconds(30));
            awaitSignal("renew." + loser + "." + round, Duration.ofSeconds(30));
            awaitSignal("takeover." + loser + "." + round, Duration.ofSeconds(30));
            awaitSignal("protectedWrite." + loser + "." + round, Duration.ofSeconds(30));
            String observedA = signal("observed.A." + round);
            String observedB = signal("observed.B." + round);

            assertEquals(winnerOwner, dbOwner,
                    "Database owner must equal the winner's reported owner (round " + round + ")");
            assertEquals(dbOwner, observedA, "Process A must observe the committed owner");
            assertEquals(dbOwner, observedB, "Process B must observe the committed owner");

            assertEquals("true", signal("renew." + winner + "." + round),
                    "The winner must be able to renew its lease in round " + round);
            assertEquals("false", signal("renew." + loser + "." + round),
                    "The loser must not be able to renew in round " + round);
            assertEquals("DENIED", signal("takeover." + loser + "." + round),
                    "The loser must not take over a valid lease in round " + round);
            assertTrue(signal("protectedWrite." + loser + "." + round)
                            .startsWith("REJECTED:JobIngestionOwnershipException"),
                    "The loser's protected write must be rejected in round " + round
                            + " but was " + signal("protectedWrite." + loser + "." + round));

            execute("insert into harness_signals (signal_key, signal_value, updated_at) values "
                            + "('release.race', ?, localtimestamp(6)) on duplicate key update "
                            + "signal_value = values(signal_value), updated_at = localtimestamp(6)",
                    String.valueOf(round));
            awaitValue("done.A." + round, Duration.ofSeconds(60));
            awaitValue("done.B." + round, Duration.ofSeconds(60));
        }

        assertEquals(0, waitForExit(first, Duration.ofSeconds(CHILD_TIMEOUT_SECONDS)),
                "Process A must exit cleanly\n" + tail(first.log()));
        assertEquals(0, waitForExit(second, Duration.ofSeconds(CHILD_TIMEOUT_SECONDS)),
                "Process B must exit cleanly\n" + tail(second.log()));
        assertEquals(rounds, queryInt("select count(*) from job_ingestion_locks"),
                "Every round must leave exactly one lock row");
        assertEquals(0, queryInt("select count(*) from job_postings"),
                "A process without ownership must never insert a posting");
    }

    // --------------------------------------------------- heartbeat + takeover

    @Test
    @Order(2)
    void heartbeatRenewsDuringProviderIoAndAbruptKillIsRecoveredByTakeover() throws Exception {
        Child holder = start("holder", "A", List.of("--harness.mode=holder"), null);
        awaitSignal("provider.entered.A", Duration.ofSeconds(CHILD_TIMEOUT_SECONDS));

        String ownerA = queryString("select owner_id from job_ingestion_locks where lock_name = ?", LOCK);
        assertNotNull(ownerA, "Holder must own the lock while blocked in provider I/O");
        LocalDateTime firstExpiry = queryTimestamp(
                "select expires_at from job_ingestion_locks where lock_name = ?", LOCK);

        // The heartbeat must advance the lease while the ingestion thread is blocked
        // inside the controlled provider call (outside every transaction).
        awaitCondition("lease renewal during provider I/O", () -> {
            LocalDateTime expiry = queryTimestamp(
                    "select expires_at from job_ingestion_locks where lock_name = ?", LOCK);
            return expiry != null && expiry.isAfter(firstExpiry);
        }, Duration.ofSeconds(20));
        LocalDateTime renewedExpiry = queryTimestamp(
                "select expires_at from job_ingestion_locks where lock_name = ?", LOCK);
        System.out.println("PHASE18-HEARTBEAT owner=" + ownerA
                + " firstExpiry=" + firstExpiry + " renewedExpiry=" + renewedExpiry);

        String writeKey = "takeover-" + UUID.randomUUID();
        Child contender = start("contender", "B",
                List.of("--harness.mode=contender", "--harness.timeout-ms=90000",
                        "--harness.write-key=" + writeKey),
                null);

        // B must be denied while A's lease is still valid.
        awaitSignal("denied.B", Duration.ofSeconds(120));
        assertEquals(ownerA, queryString(
                        "select owner_id from job_ingestion_locks where lock_name = ?", LOCK),
                "The lease must still belong to A while B is being denied");
        assertTrue(queryInt("select count(*) from job_ingestion_locks where lock_name = ? "
                        + "and expires_at > localtimestamp(6)", LOCK) == 1,
                "A's lease must still be valid when B's first acquisition is denied");
        Integer connections = sampleConnections(3);
        System.out.println("PHASE18-CONNECTIONS maxObservedWhileBothAlive=" + connections);

        // Abrupt termination: no shutdown hook, no heartbeat close, no release.
        long killEpochMillis = System.currentTimeMillis();
        holder.process().destroyForcibly();
        int killedExit = waitForExit(holder, Duration.ofSeconds(30));
        assertFalse(holder.process().isAlive(), "Process A must be terminated");
        System.out.println("PHASE18-KILL pid=" + holder.pid() + " exitCode=" + killedExit
                + " epochMillis=" + killEpochMillis);

        awaitCondition("A's lease to expire after the crash", () -> queryInt(
                        "select count(*) from job_ingestion_locks where lock_name = ? "
                                + "and expires_at < localtimestamp(6)", LOCK) == 1,
                Duration.ofSeconds(40));
        LocalDateTime expiredAt = queryTimestamp(
                "select expires_at from job_ingestion_locks where lock_name = ?", LOCK);

        String ownerB = awaitValue("tookover.B", Duration.ofSeconds(120));
        long takeoverEpochMillis = Long.parseLong(signal("tookover.at.B"));
        assertEquals(0, waitForExit(contender, Duration.ofSeconds(120)),
                "Contender must exit cleanly after takeover\n" + tail(contender.log()));

        assertNotEquals(ownerA, ownerB, "The takeover owner must differ from the crashed owner");
        assertEquals(ownerB, queryString(
                "select owner_id from job_ingestion_locks where lock_name = ?", LOCK),
                "The database must record the new owner");
        assertEquals(writeKey, signal("wrote.B"), "The new owner must be able to persist a posting");
        assertEquals(1, queryInt("select count(*) from job_postings where dedupe_key = ?", writeKey),
                "The new owner's guarded write must commit");
        assertEquals(1, queryInt("select count(*) from job_ingestion_runs"),
                "Only the crashed run row may exist");
        assertEquals("RUNNING", queryString("select status from job_ingestion_runs"),
                "A crashed worker must not have finalized its run");
        assertNull(queryTimestamp("select finished_at from job_ingestion_runs"),
                "A crashed worker must not have recorded a successful finish");
        assertEquals(1, queryInt("select count(*) from job_postings"),
                "The crashed worker's provider never returned, so it cannot have inserted a posting");

        System.out.println("PHASE18-TAKEOVER killedOwner=" + ownerA + " newOwner=" + ownerB
                + " leaseExpiredAt=" + expiredAt
                + " takeoverAfterKillMs=" + (takeoverEpochMillis - killEpochMillis)
                + " deniedAttempts=" + signal("contender.denied.B"));
    }

    // ------------------------------------------------------- stale rejection

    @Test
    @Order(3)
    void aLiveStaleWorkerCannotWriteOrFinalizeAfterTakeover() throws Exception {
        String staleKey = "stale-key-" + UUID.randomUUID();
        Child stale = start("stale", "A",
                List.of("--harness.mode=stale-holder", "--harness.write-key=" + staleKey), null);
        awaitSignal("held.A", Duration.ofSeconds(CHILD_TIMEOUT_SECONDS));
        String ownerA = signal("held.A");
        String runId = signal("runId.A");

        // Revoke A's lease as a paused/partitioned worker would experience it.
        assertEquals(1, execute("update job_ingestion_locks set expires_at = "
                + "localtimestamp(6) - interval 2 second where lock_name = ?", LOCK));

        String writeKey = "new-owner-" + UUID.randomUUID();
        Child contender = start("stale-contender", "B",
                List.of("--harness.mode=contender", "--harness.timeout-ms=90000",
                        "--harness.write-key=" + writeKey), null);

        String ownerB = awaitValue("tookover.B", Duration.ofSeconds(120));
        assertEquals(0, waitForExit(contender, Duration.ofSeconds(120)),
                "New owner must complete its guarded write\n" + tail(contender.log()));
        assertNotEquals(ownerA, ownerB, "Takeover must produce a new owner");

        awaitSignalValue("ownershipLost.A", "true", Duration.ofSeconds(60));
        execute("insert into harness_signals (signal_key, signal_value, updated_at) values "
                        + "('stale.go', '1', localtimestamp(6)) on duplicate key update "
                        + "signal_value = values(signal_value), updated_at = localtimestamp(6)");

        assertEquals(0, waitForExit(stale, Duration.ofSeconds(90)),
                "Stale process must finish reporting\n" + tail(stale.log()));

        assertEquals("THREW:OwnershipLostException", signal("assertOwner.A"),
                "assertOwner() must stop further processing after ownership loss");
        assertEquals("false", signal("renew.afterTakeover.A"),
                "A stale owner must not be able to renew");
        assertTrue(signal("protectedWrite.A").startsWith("REJECTED:JobIngestionOwnershipException"),
                "A stale owner's protected write must be rejected, was " + signal("protectedWrite.A"));
        assertTrue(signal("finalize.A").startsWith("REJECTED:JobIngestionOwnershipException"),
                "A stale owner's success finalization must be rejected, was " + signal("finalize.A"));

        assertEquals(1, queryInt("select count(*) from job_postings where dedupe_key = ?", writeKey),
                "The new owner's posting must exist");
        assertEquals(0, queryInt("select count(*) from job_postings where dedupe_key = ?", staleKey),
                "The stale owner's posting must never exist");
        assertEquals("RUNNING", queryString("select status from job_ingestion_runs where id = ?",
                        Long.valueOf(runId)),
                "The stale run must remain RUNNING, never SUCCESS");
        assertNull(queryTimestamp("select finished_at from job_ingestion_runs where id = ?",
                Long.valueOf(runId)), "The stale run must not be finalized");
        System.out.println("PHASE18-STALE staleOwner=" + ownerA + " newOwner=" + ownerB
                + " failureReason=" + signal("failureReason.A")
                + " assertOwner=" + signal("assertOwner.A")
                + " protectedWrite=" + signal("protectedWrite.A")
                + " finalize=" + signal("finalize.A"));
    }

    // ---------------------------------------------------------- graceful stop

    @Test
    @Order(4)
    void gracefulShutdownWaitsForHeartbeatThenReleasesBeforeExiting() throws Exception {
        Child stopper = start("shutdown", "A", List.of("--harness.mode=shutdown"), null);
        awaitSignal("held.A", Duration.ofSeconds(CHILD_TIMEOUT_SECONDS));
        String ownerA = signal("held.A");
        int threadsBefore = Integer.parseInt(signal("threads.before.A"));
        assertTrue(threadsBefore >= 1, "A live heartbeat thread must exist before shutdown");

        String writeKey = "shutdown-takeover-" + UUID.randomUUID();
        Child contender = start("shutdown-contender", "B",
                List.of("--harness.mode=contender", "--harness.timeout-ms=90000",
                        "--harness.write-key=" + writeKey), null);
        awaitSignal("denied.B", Duration.ofSeconds(120));
        assertEquals(ownerA, queryString(
                        "select owner_id from job_ingestion_locks where lock_name = ?", LOCK),
                "The contender must be denied while A still holds a valid lease");
        assertNull(signal("tookover.B"), "The contender must not acquire before release");

        execute("insert into harness_signals (signal_key, signal_value, updated_at) values "
                        + "('shutdown.go', '1', localtimestamp(6)) on duplicate key update "
                        + "signal_value = values(signal_value), updated_at = localtimestamp(6)");

        assertEquals(0, waitForExit(stopper, Duration.ofSeconds(90)),
                "Graceful shutdown must exit cleanly\n" + tail(stopper.log()));

        assertEquals("1", signal("closed.A"), "heartbeat.close() must have run");
        assertEquals("1", signal("released.A"), "lock release must have been attempted");
        long closedAt = Long.parseLong(signal("phase.closed.A"));
        long releasedAt = Long.parseLong(signal("phase.released.A"));
        assertTrue(releasedAt >= closedAt,
                "Release must be attempted after the heartbeat close barrier");
        assertEquals("false", signal("renewAfterRelease.A"),
                "A renewal after release must return false (no resurrection)");
        assertEquals("0", signal("threads.after.A"),
                "The heartbeat executor thread must terminate cleanly");

        String ownerB = awaitValue("tookover.B", Duration.ofSeconds(120));
        assertEquals(0, waitForExit(contender, Duration.ofSeconds(120)),
                "The contender must acquire after the graceful release\n" + tail(contender.log()));
        assertNotEquals(ownerA, ownerB, "Takeover after graceful release must use a different owner");
        long takeoverAt = Long.parseLong(signal("tookover.at.B"));
        assertTrue(takeoverAt >= releasedAt,
                "B must take over only after A released the lease");
        assertEquals(1, queryInt("select count(*) from job_postings where dedupe_key = ?", writeKey),
                "The next owner must be able to write after a graceful release");

        System.out.println("PHASE18-SHUTDOWN owner=" + ownerA
                + " heartbeatThreadsBefore=" + threadsBefore
                + " heartbeatThreadsAfter=" + signal("threads.after.A")
                + " renewAfterRelease=" + signal("renewAfterRelease.A")
                + " releaseDelayMs=" + (releasedAt - closedAt)
                + " takeoverAfterReleaseMs=" + (takeoverAt - releasedAt)
                + " newOwner=" + ownerB);
    }

    // --------------------------------------------------------------- helpers

    private record Child(Process process, long pid, Path log) {
    }

    private static Child start(String label, String process, List<String> harnessArgs,
                               String ddlAuto) throws IOException {
        List<String> args = new ArrayList<>();
        args.add("-Dspring.devtools.restart.enabled=false");
        args.add("-Dfile.encoding=UTF-8");
        args.add("-cp");
        args.add(classpath);
        args.add(HarnessWorker.class.getName());
        args.add("--spring.datasource.url=" + MYSQL.getJdbcUrl());
        args.add("--spring.datasource.username=" + MYSQL.getUsername());
        args.add("--spring.datasource.password=" + MYSQL.getPassword());
        args.add("--spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver");
        args.add("--spring.jpa.hibernate.ddl-auto=" + (ddlAuto == null ? "none" : ddlAuto));
        args.add("--spring.jpa.open-in-view=false");
        args.add("--spring.main.web-application-type=none");
        args.add("--spring.main.banner-mode=off");
        args.add("--spring.jmx.enabled=false");
        args.add("--spring.task.scheduling.enabled=false");
        args.add("--logging.level.root=WARN");
        args.add("--logging.level.org.hibernate=ERROR");
        args.add("--jwt.secret=phase18-harness-secret-key-at-least-32-bytes");
        args.add("--otp.enabled=true");
        args.add("--otp.hmac-secret=phase18-harness-hmac-secret-at-least-32b");
        args.add("--spring.security.oauth2.client.registration.google.client-id=test-google");
        args.add("--spring.security.oauth2.client.registration.google.client-secret=test-google-secret");
        args.add("--spring.security.oauth2.client.registration.github.client-id=test-github");
        args.add("--spring.security.oauth2.client.registration.github.client-secret=test-github-secret");
        args.add("--job.ingestion.feed-urls=");
        args.add("--job.ingestion.enabled=true");
        args.add("--job.expiry.enabled=false");
        args.add("--job.ingestion.lock.lease=PT4S");
        args.add("--job.ingestion.lock.heartbeat=PT1S");
        args.add("--job.ingestion.lock.heartbeat-retry-delay=PT0.25S");
        args.add("--harness.process=" + process);
        args.addAll(harnessArgs);

        Path argFile = artifacts.resolve(label + "-" + UUID.randomUUID() + ".args");
        Files.writeString(argFile, toArgumentFile(args), StandardCharsets.UTF_8);
        Path log = artifacts.resolve(label + "-" + System.currentTimeMillis() + ".log");

        ProcessBuilder builder = new ProcessBuilder(javaBin, "@" + argFile.toAbsolutePath());
        builder.redirectErrorStream(true);
        builder.redirectOutput(log.toFile());
        Process osProcess = builder.start();
        Child child = new Child(osProcess, osProcess.pid(), log);
        STARTED.add(child);
        System.out.println("PHASE18-CHILD label=" + label + " pid=" + child.pid() + " log=" + log);
        return child;
    }

    /** Java @argfile: one argument per line; forward slashes avoid escape handling. */
    private static String toArgumentFile(List<String> args) {
        StringBuilder out = new StringBuilder();
        for (String arg : args) {
            String normalized = arg.replace('\\', '/');
            if (normalized.contains(" ") || normalized.contains(";") || normalized.contains("\t")) {
                out.append('"').append(normalized).append('"');
            } else {
                out.append(normalized);
            }
            out.append('\n');
        }
        return out.toString();
    }

    private static int waitForExit(Child child, Duration timeout) throws InterruptedException {
        boolean finished = child.process().waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
        if (!finished) {
            child.process().destroyForcibly();
            child.process().waitFor(10, TimeUnit.SECONDS);
            return Integer.MIN_VALUE;
        }
        return child.process().exitValue();
    }

    private static void killAll() {
        for (Child child : List.copyOf(STARTED)) {
            if (child.process().isAlive()) {
                child.process().destroyForcibly();
                try {
                    child.process().waitFor(15, TimeUnit.SECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        STARTED.clear();
    }

    private static String tail(Path log) {
        try {
            List<String> lines = Files.readAllLines(log, StandardCharsets.UTF_8);
            int from = Math.max(0, lines.size() - 40);
            return "----- " + log + " (tail) -----\n" + String.join("\n", lines.subList(from, lines.size()));
        } catch (IOException ex) {
            return "could not read " + log + ": " + ex.getMessage();
        }
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
    }

    private static int execute(String sql, Object... params) throws SQLException {
        try (var statement = control.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                statement.setObject(i + 1, params[i]);
            }
            statement.execute();
            return statement.getUpdateCount();
        }
    }

    private static String queryString(String sql, Object... params) throws SQLException {
        try (var statement = control.prepareStatement(sql)) {
            bind(statement, params);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getString(1) : null;
            }
        }
    }

    private static Integer queryInt(String sql, Object... params) throws SQLException {
        try (var statement = control.prepareStatement(sql)) {
            bind(statement, params);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : null;
            }
        }
    }

    private static LocalDateTime queryTimestamp(String sql, Object... params) throws SQLException {
        try (var statement = control.prepareStatement(sql)) {
            bind(statement, params);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                Timestamp value = result.getTimestamp(1);
                return value == null ? null : value.toLocalDateTime();
            }
        }
    }

    private static void bind(java.sql.PreparedStatement statement, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            statement.setObject(i + 1, params[i]);
        }
    }

    private static String signal(String key) throws SQLException {
        return queryString("select signal_value from harness_signals where signal_key = ?", key);
    }

    private static void awaitSignal(String key, Duration timeout) throws Exception {
        awaitCondition("signal " + key, () -> signal(key) != null, timeout);
    }

    private static String awaitValue(String key, Duration timeout) throws Exception {
        awaitCondition("signal " + key + " value", () -> signal(key) != null, timeout);
        return signal(key);
    }

    private static void awaitSignalValue(String key, String value, Duration timeout) throws Exception {
        awaitCondition("signal " + key + "=" + value, () -> value.equals(signal(key)), timeout);
    }

    private static void awaitCondition(String description, Callable<Boolean> condition,
                                       Duration timeout) throws Exception {
        long deadline = System.nanoTime() + timeout.toNanos();
        Exception last = null;
        while (System.nanoTime() < deadline) {
            try {
                if (Boolean.TRUE.equals(condition.call())) return;
                last = null;
            } catch (Exception ex) {
                last = ex;
            }
            Thread.sleep(50L);
        }
        throw new AssertionError("Timed out waiting for " + description
                + (last == null ? "" : " (last error: " + last + ")"));
    }

    private static Integer sampleConnections(int samples) throws Exception {
        int max = 0;
        for (int i = 0; i < samples; i++) {
            Integer current = queryInt("select count(*) from information_schema.processlist "
                    + "where db = database()");
            if (current != null && current > max) max = current;
            Thread.sleep(300L);
        }
        return max;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }
}
