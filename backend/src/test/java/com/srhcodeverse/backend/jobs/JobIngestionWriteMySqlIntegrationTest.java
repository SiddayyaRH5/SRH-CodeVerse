package com.srhcodeverse.backend.jobs;

import com.srhcodeverse.backend.jobs.entity.EmploymentType;
import com.srhcodeverse.backend.jobs.entity.JobIngestionLock;
import com.srhcodeverse.backend.jobs.entity.JobIngestionRun;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.entity.WorkArrangement;
import com.srhcodeverse.backend.jobs.repository.JobIngestionLockRepository;
import com.srhcodeverse.backend.jobs.repository.JobIngestionRunRepository;
import com.srhcodeverse.backend.jobs.repository.JobPostingRepository;
import com.srhcodeverse.backend.jobs.service.DatabaseClock;
import com.srhcodeverse.backend.jobs.service.IngestionLeaseHeartbeat;
import com.srhcodeverse.backend.jobs.service.JobExpiryService;
import com.srhcodeverse.backend.jobs.service.JobIngestionLockService;
import com.srhcodeverse.backend.jobs.service.JobIngestionOwnershipException;
import com.srhcodeverse.backend.jobs.service.JobIngestionService;
import com.srhcodeverse.backend.jobs.service.JobIngestionWriteService;
import com.srhcodeverse.backend.jobs.service.JobIngestionWriteService.JobWriteOutcome;
import com.srhcodeverse.backend.jobs.service.JobIngestionWriteService.JobWriteResult;
import com.srhcodeverse.backend.jobs.service.JobIngestionWriteService.RunCompletion;
import com.srhcodeverse.backend.jobs.source.JobSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Real MySQL 8.4 / InnoDB verification of the L4 protected-write architecture.
 * No mocks and no H2 substitution: the real lock service, write service and
 * repositories run against a disposable local MySQL 8.4 container.
 */
@SpringBootTest
@Testcontainers
@Import(JobIngestionWriteMySqlIntegrationTest.BlockingSourceConfig.class)
@TestPropertySource(properties = {
        "jwt.secret=mysql-write-test-secret-key-at-least-32b",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=mysql-write-hmac-secret-at-least-32b",
        "spring.jpa.hibernate.ddl-auto=update",
        "job.ingestion.enabled=true",
        "job.ingestion.feed-urls=",
        "job.ingestion.lock.heartbeat=PT1S",
        "job.ingestion.lock.heartbeat-retry-delay=PT0.2S"
})
class JobIngestionWriteMySqlIntegrationTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("srh_write_test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
    }

    private static final String LOCK = JobIngestionLockService.INGESTION_LOCK;

    @TestConfiguration
    static class BlockingSourceConfig {
        @Bean
        BlockingJobSource blockingJobSource() {
            return new BlockingJobSource();
        }
    }

    static class BlockingJobSource implements JobSource {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        final AtomicBoolean transactionActiveDuringFetch = new AtomicBoolean(false);

        void reset() {
            entered = new CountDownLatch(1);
            release = new CountDownLatch(1);
            transactionActiveDuringFetch.set(false);
        }

        @Override
        public String name() {
            return "blocking-provider";
        }

        @Override
        public List<DiscoveredJob> fetch(int limit) throws JobSourceException {
            transactionActiveDuringFetch.set(TransactionSynchronizationManager.isActualTransactionActive());
            entered.countDown();
            try {
                if (!release.await(30, TimeUnit.SECONDS)) {
                    throw new JobSourceException("test provider was never released");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new JobSourceException("interrupted", ex);
            }
            String url = "https://jobs.example.test/" + UUID.randomUUID();
            return List.of(new DiscoveredJob(
                    "Java Developer", "Acme", "Bengaluru", "FULL_TIME", "ON_SITE",
                    "0-2 years", 1, "A validated job description", url, url,
                    UUID.randomUUID().toString(), null, null, "INR", null, null, "Java,Spring"));
        }
    }

    @Autowired private JobIngestionService ingestionService;
    @Autowired private JobIngestionWriteService writeService;
    @Autowired private JobExpiryService expiryService;
    @Autowired private JobIngestionLockService lockService;
    @Autowired private IngestionLeaseHeartbeat heartbeat;
    @Autowired private JobIngestionLockRepository lockRepository;
    @Autowired private JobIngestionRunRepository runRepository;
    @Autowired private JobPostingRepository jobPostingRepository;
    @Autowired private DatabaseClock databaseClock;
    @Autowired private DataSource dataSource;
    @Autowired private BlockingJobSource provider;

    @BeforeEach
    void clean() {
        jobPostingRepository.deleteAll();
        runRepository.deleteAll();
        lockRepository.deleteAll();
        heartbeat.close();
        provider.reset();
    }

    @Test
    void realMySqlInnoDbAcceptsProtectedWrites() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertEquals("MySQL", connection.getMetaData().getDatabaseProductName());
            try (Statement statement = connection.createStatement();
                 ResultSet engine = statement.executeQuery(
                         "select ENGINE from information_schema.TABLES "
                                 + "where TABLE_SCHEMA = database() and TABLE_NAME = 'job_ingestion_locks'")) {
                assertTrue(engine.next());
                assertEquals("InnoDB", engine.getString(1));
            }
        }

        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            JobIngestionRun run = writeService.startRun(owner, "MANUAL");
            assertNotNull(run.getId());

            JobWriteResult result = writeService.persistJob(owner, "mysql-key",
                    () -> posting("MySQL job", "mysql-key"), job -> false);
            assertEquals(JobWriteOutcome.INSERTED, result.outcome());
            assertEquals(1, jobPostingRepository.count());
        } finally {
            lockService.release(LOCK, owner);
        }
    }

    @Test
    void wrongOwnerIsRejectedOnMySql() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            assertThrows(JobIngestionOwnershipException.class,
                    () -> writeService.startRun("not-the-owner", "MANUAL"));
            assertEquals(0, runRepository.count());
        } finally {
            lockService.release(LOCK, owner);
        }
    }

    @Test
    void missingLockRowIsRejectedOnMySql() {
        assertThrows(JobIngestionOwnershipException.class,
                () -> writeService.startRun("any-owner", "MANUAL"));
        assertEquals(0, runRepository.count());
    }

    @Test
    void expiredLeaseIsRejectedOnMySql() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        expireLease();
        assertThrows(JobIngestionOwnershipException.class,
                () -> writeService.startRun(owner, "MANUAL"));
        assertEquals(0, runRepository.count());
    }

    @Test
    void staleWorkerCannotInsertUpdateOrFinalizeOnMySql() {
        String firstOwner = lockService.acquire(LOCK).orElseThrow();
        JobIngestionRun run = writeService.startRun(firstOwner, "MANUAL");
        writeService.persistJob(firstOwner, "mysql-existing",
                () -> posting("Original", "mysql-existing"), job -> false);

        expireLease();
        String secondOwner = lockService.acquire(LOCK).orElseThrow();

        // Stale update
        assertThrows(JobIngestionOwnershipException.class,
                () -> writeService.persistJob(firstOwner, "mysql-existing",
                        () -> posting("unused", "mysql-existing"),
                        job -> {
                            job.setTitle("STALE");
                            return true;
                        }));
        assertEquals("Original",
                jobPostingRepository.findByDedupeKey("mysql-existing").orElseThrow().getTitle());

        // Stale insert
        assertThrows(JobIngestionOwnershipException.class,
                () -> writeService.persistJob(firstOwner, "mysql-stale-insert",
                        () -> posting("Stale insert", "mysql-stale-insert"), job -> false));
        assertFalse(jobPostingRepository.existsByDedupeKey("mysql-stale-insert"));

        // Stale success finalization
        assertThrows(JobIngestionOwnershipException.class,
                () -> writeService.completeRun(firstOwner, run.getId(),
                        new RunCompletion("SUCCESS", 1, 1, 0, 0, "[]")));
        JobIngestionRun after = runRepository.findById(run.getId()).orElseThrow();
        assertEquals("RUNNING", after.getStatus());
        assertNull(after.getFinishedAt());

        // Current owner still works.
        JobWriteResult current = writeService.persistJob(secondOwner, "mysql-stale-insert",
                () -> posting("Current", "mysql-stale-insert"), job -> false);
        assertEquals(JobWriteOutcome.INSERTED, current.outcome());
        lockService.release(LOCK, secondOwner);
    }

    @Test
    void twoConcurrentWritersCommitOnlyOneInsertOnMySql() throws Exception {
        String owner = lockService.acquire(LOCK).orElseThrow();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CyclicBarrier barrier = new CyclicBarrier(2);
            Callable<JobWriteResult> writer = () -> {
                barrier.await(15, TimeUnit.SECONDS);
                return writeService.persistJob(owner, "mysql-race",
                        () -> posting("Race", "mysql-race"), job -> false);
            };
            Future<JobWriteResult> first = executor.submit(writer);
            Future<JobWriteResult> second = executor.submit(writer);
            List<JobWriteOutcome> outcomes = List.of(
                    first.get(30, TimeUnit.SECONDS).outcome(),
                    second.get(30, TimeUnit.SECONDS).outcome());
            assertTrue(outcomes.contains(JobWriteOutcome.INSERTED));
            assertTrue(outcomes.contains(JobWriteOutcome.DUPLICATE));
            assertEquals(1, jobPostingRepository.count());
        } finally {
            executor.shutdownNow();
            lockService.release(LOCK, owner);
        }
    }

    @Test
    void writeFailureRollsBackOnMySql() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            writeService.persistJob(owner, "mysql-rollback",
                    () -> posting("Original", "mysql-rollback"), job -> false);
            assertThrows(IllegalStateException.class,
                    () -> writeService.persistJob(owner, "mysql-rollback",
                            () -> posting("unused", "mysql-rollback"),
                            job -> {
                                job.setTitle("ROLLED BACK");
                                throw new IllegalStateException("simulated failure");
                            }));
            assertEquals("Original",
                    jobPostingRepository.findByDedupeKey("mysql-rollback").orElseThrow().getTitle());
        } finally {
            lockService.release(LOCK, owner);
        }
    }

    /**
     * Real InnoDB proof: a renewal UPDATE blocks while a protected write holds the
     * lock row via SELECT ... FOR UPDATE, and proceeds only after that write commits.
     */
    @Test
    void selectForUpdateBlocksRenewalUntilTheProtectedWriteCommitsOnMySql() throws Exception {
        String owner = lockService.acquire(LOCK).orElseThrow();
        CountDownLatch lockRowHeld = new CountDownLatch(1);
        CountDownLatch allowWrite = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<JobWriteResult> write = executor.submit(() -> writeService.persistJob(
                    owner, "mysql-lock-proof",
                    () -> {
                        lockRowHeld.countDown();
                        try {
                            if (!allowWrite.await(20, TimeUnit.SECONDS)) {
                                throw new IllegalStateException("test never released the write");
                            }
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException("interrupted", ex);
                        }
                        return posting("Blocked write", "mysql-lock-proof");
                    },
                    job -> false));

            assertTrue(lockRowHeld.await(20, TimeUnit.SECONDS),
                    "Protected write did not acquire the row lock");

            Future<Boolean> renewal = executor.submit(() -> lockService.renew(LOCK, owner));
            // InnoDB must block the renewal while the write transaction holds the row.
            assertThrows(TimeoutException.class, () -> renewal.get(1, TimeUnit.SECONDS),
                    "Renewal should be blocked by SELECT ... FOR UPDATE");

            allowWrite.countDown();
            write.get(20, TimeUnit.SECONDS);
            assertTrue(renewal.get(20, TimeUnit.SECONDS),
                    "Renewal must succeed once the protected write commits");
        } finally {
            allowWrite.countDown();
            executor.shutdownNow();
            lockService.release(LOCK, owner);
        }
    }

    @Test
    void heartbeatRenewsDuringProviderIoOnMySql() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<Map<String, Object>> run;
        try {
            run = executor.submit(() -> ingestionService.runIngestion("MANUAL"));
            assertTrue(provider.entered.await(30, TimeUnit.SECONDS));

            JobIngestionLock firstObservation = lockRepository.findById(LOCK).orElseThrow();
            LocalDateTime firstExpiry = firstObservation.getExpiresAt();

            await().atMost(Duration.ofSeconds(15)).pollInterval(Duration.ofMillis(250))
                    .until(() -> lockRepository.findById(LOCK).orElseThrow()
                            .getExpiresAt().isAfter(firstExpiry));

            assertFalse(provider.transactionActiveDuringFetch.get(),
                    "Provider I/O must run outside a transaction on MySQL too");
            assertFalse(heartbeat.isOwnershipLost(), heartbeat.failureReason());

            provider.release.countDown();
            Map<String, Object> summary = run.get(45, TimeUnit.SECONDS);
            assertEquals("SUCCESS", summary.get("status"));
            assertEquals(1, summary.get("published"));
            assertFalse(heartbeat.isOwnershipLost(), heartbeat.failureReason());

            String reacquired = lockService.acquire(LOCK)
                    .orElseThrow(() -> new AssertionError("Lock was not released after the run"));
            lockService.release(LOCK, reacquired);
        } finally {
            provider.release.countDown();
            executor.shutdownNow();
        }
    }

    /** Defect 3: a committed expiry cannot be revived by a later ingestion update. */
    @Test
    void committedExpiryIsNotRevivedByIngestionUpdateOnMySql() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            JobPosting job = posting("Original", "mysql-expiry-seq");
            job.setExpiresAt(databaseClock.now().minusDays(1));
            writeService.persistJob(owner, "mysql-expiry-seq", () -> job, existing -> false);

            assertEquals(1, expiryService.expireStaleJobs());

            JobWriteResult result = writeService.persistJob(owner, "mysql-expiry-seq",
                    () -> posting("unused", "mysql-expiry-seq"),
                    existing -> {
                        existing.setTitle("REVIVED BY STALE INGESTION");
                        return true;
                    });

            assertEquals(JobWriteOutcome.DUPLICATE, result.outcome());
            assertFalse(result.changed(), "An EXPIRED job must not be mutated by ingestion");
            JobPosting after = jobPostingRepository.findByDedupeKey("mysql-expiry-seq").orElseThrow();
            assertEquals(JobStatus.EXPIRED, after.getStatus());
            assertEquals("Original", after.getTitle());
        } finally {
            lockService.release(LOCK, owner);
        }
    }

    /**
     * Defect 3: real InnoDB proof that expiry is serialized with ingestion on the
     * posting row. Ingestion holds the row lock while its update is in flight; the
     * expiry conditional update blocks, then commits the EXPIRED transition after
     * ingestion commits, so the expiry is never overwritten.
     */
    @Test
    void expirationWinsWhenIngestionHoldsTheRowLockOnMySql() throws Exception {
        String owner = lockService.acquire(LOCK).orElseThrow();
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch mutatorEntered = new CountDownLatch(1);
        CountDownLatch allowCommit = new CountDownLatch(1);
        try {
            JobPosting job = posting("Original", "mysql-expiry-lock-race");
            job.setExpiresAt(databaseClock.now().minusDays(1));
            writeService.persistJob(owner, "mysql-expiry-lock-race", () -> job, existing -> false);

            Future<JobWriteResult> ingestion = executor.submit(() -> writeService.persistJob(
                    owner, "mysql-expiry-lock-race",
                    () -> posting("unused", "mysql-expiry-lock-race"),
                    existing -> {
                        mutatorEntered.countDown();
                        try {
                            if (!allowCommit.await(20, TimeUnit.SECONDS)) {
                                throw new IllegalStateException("test never released ingestion");
                            }
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException("interrupted", ex);
                        }
                        existing.setTitle("INGESTION UPDATE");
                        return true;
                    }));

            assertTrue(mutatorEntered.await(20, TimeUnit.SECONDS),
                    "Ingestion must hold the posting row lock before expiry runs");

            Future<Integer> expiry = executor.submit(expiryService::expireStaleJobs);

            allowCommit.countDown();
            ingestion.get(30, TimeUnit.SECONDS);
            assertTrue(expiry.get(30, TimeUnit.SECONDS) >= 1,
                    "Expiry must commit after the ingestion transaction releases the row");

            JobPosting after = jobPostingRepository
                    .findByDedupeKey("mysql-expiry-lock-race").orElseThrow();
            assertEquals(JobStatus.EXPIRED, after.getStatus(),
                    "Expiry must not be overwritten by the concurrent ingestion update");
            assertEquals("INGESTION UPDATE", after.getTitle(),
                    "The ingestion field update is preserved; the status transition still expires");
        } finally {
            allowCommit.countDown();
            executor.shutdownNow();
            lockService.release(LOCK, owner);
        }
    }

    /** Defect 3: a still-published job keeps accepting legitimate ingestion updates. */
    @Test
    void publishedJobStillReceivesUpdatesOnMySql() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            JobPosting job = posting("Original", "mysql-live-update");
            writeService.persistJob(owner, "mysql-live-update", () -> job, existing -> false);

            JobWriteResult result = writeService.persistJob(owner, "mysql-live-update",
                    () -> posting("unused", "mysql-live-update"),
                    existing -> {
                        existing.setTitle("Legitimate update");
                        return true;
                    });

            assertTrue(result.changed());
            JobPosting after = jobPostingRepository.findByDedupeKey("mysql-live-update").orElseThrow();
            assertEquals(JobStatus.PUBLISHED, after.getStatus());
            assertEquals("Legitimate update", after.getTitle());
        } finally {
            lockService.release(LOCK, owner);
        }
    }

    // --------------------------------------------------------------- helpers

    private void expireLease() {
        JobIngestionLock lock = lockRepository.findById(LOCK).orElseThrow();
        lock.setExpiresAt(databaseClock.now().minusMinutes(1));
        lockRepository.save(lock);
    }

    private JobPosting posting(String title, String dedupeKey) {
        LocalDateTime now = LocalDateTime.now();
        String url = "https://jobs.example.test/" + dedupeKey + "-" + UUID.randomUUID();
        return JobPosting.builder()
                .title(title).companyName("Acme").description("Description")
                .employmentType(EmploymentType.FULL_TIME).workArrangement(WorkArrangement.ON_SITE)
                .location("Bengaluru").status(JobStatus.PUBLISHED)
                .createdAt(now).publishedAt(now)
                .sourceName("test").sourceUrl(url).canonicalUrl(url)
                .dedupeKey(dedupeKey)
                .discoveredAt(now).expiresAt(now.plusDays(14))
                .build();
    }
}
