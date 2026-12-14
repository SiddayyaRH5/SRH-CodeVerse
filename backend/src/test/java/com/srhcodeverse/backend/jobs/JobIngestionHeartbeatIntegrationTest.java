package com.srhcodeverse.backend.jobs;

import com.srhcodeverse.backend.jobs.entity.JobIngestionLock;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.repository.JobIngestionLockRepository;
import com.srhcodeverse.backend.jobs.repository.JobIngestionRunRepository;
import com.srhcodeverse.backend.jobs.repository.JobPostingRepository;
import com.srhcodeverse.backend.jobs.service.DatabaseClock;
import com.srhcodeverse.backend.jobs.service.IngestionLeaseHeartbeat;
import com.srhcodeverse.backend.jobs.service.JobIngestionLockService;
import com.srhcodeverse.backend.jobs.service.JobIngestionService;
import com.srhcodeverse.backend.jobs.source.JobSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * L3/L4 interaction: the heartbeat must renew the lease on its own thread while
 * the ingestion thread is blocked in provider I/O (outside every transaction), and
 * the run must still be able to perform guarded writes afterwards.
 */
@SpringBootTest
@Import(JobIngestionHeartbeatIntegrationTest.BlockingSourceConfig.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:jobheartbeat;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=job-heartbeat-test-secret-key-at-least-32b",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=job-heartbeat-hmac-secret-at-least-32b",
        "job.ingestion.enabled=true",
        "job.ingestion.feed-urls=",
        "job.ingestion.lock.lease=PT15M",
        // Short heartbeat so the test observes multiple renewals without waiting minutes.
        "job.ingestion.lock.heartbeat=PT1S",
        "job.ingestion.lock.heartbeat-retry-delay=PT0.2S"
})
class JobIngestionHeartbeatIntegrationTest {

    private static final String LOCK = JobIngestionLockService.INGESTION_LOCK;

    @TestConfiguration
    static class BlockingSourceConfig {
        @Bean
        BlockingJobSource blockingJobSource() {
            return new BlockingJobSource();
        }
    }

    /** Stand-in for a slow provider HTTP call on the ingestion thread. */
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
                if (!release.await(20, TimeUnit.SECONDS)) {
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
    @Autowired private JobIngestionLockService lockService;
    @Autowired private IngestionLeaseHeartbeat heartbeat;
    @Autowired private JobIngestionLockRepository lockRepository;
    @Autowired private JobIngestionRunRepository runRepository;
    @Autowired private JobPostingRepository jobPostingRepository;
    @Autowired private DatabaseClock databaseClock;
    @Autowired private BlockingJobSource provider;

    @BeforeEach
    void clean() {
        jobPostingRepository.deleteAll();
        runRepository.deleteAll();
        lockRepository.deleteAll();
        // A previous failed test must not leave a live heartbeat behind.
        heartbeat.close();
        provider.reset();
    }

    @Test
    void heartbeatRenewsDuringProviderIoAndTheRunStillCommits() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<Map<String, Object>> run;
        try {
            run = executor.submit(() -> ingestionService.runIngestion("MANUAL"));

            // The run holds the lock and is blocked inside provider I/O.
            assertTrue(provider.entered.await(20, TimeUnit.SECONDS),
                    "Ingestion did not reach the blocking provider");

            JobIngestionLock firstObservation = lockRepository.findById(LOCK).orElseThrow();
            LocalDateTime firstExpiry = firstObservation.getExpiresAt();
            String owner = firstObservation.getOwnerId();

            // The heartbeat runs on a different thread and must advance the lease
            // even though the ingestion thread is not in any transaction.
            await().atMost(Duration.ofSeconds(15)).pollInterval(Duration.ofMillis(200))
                    .until(() -> {
                        JobIngestionLock current = lockRepository.findById(LOCK).orElseThrow();
                        return current.getExpiresAt().isAfter(firstExpiry);
                    });

            assertFalse(provider.transactionActiveDuringFetch.get(),
                    "Provider I/O must execute outside a database transaction");
            assertFalse(heartbeat.isOwnershipLost(),
                    "Heartbeat must still own the lease during provider I/O: " + heartbeat.failureReason());

            provider.release.countDown();
            Map<String, Object> summary = run.get(30, TimeUnit.SECONDS);

            assertEquals("SUCCESS", summary.get("status"));
            assertEquals(1, summary.get("published"));
            JobPosting saved = jobPostingRepository.findAll().get(0);
            assertNotNull(saved.getId());
            assertFalse(heartbeat.isOwnershipLost(), heartbeat.failureReason());

            // The run must have released the lock after finishing.
            String reacquired = lockService.acquire(LOCK)
                    .orElseThrow(() -> new AssertionError("Lock must be released after the run"));
            assertNotNull(owner);
            assertFalse(owner.isBlank());

            // Heartbeat shutdown is reliable across a fresh start/close cycle.
            heartbeat.start(reacquired);
            heartbeat.close();
            lockService.release(LOCK, reacquired);
            assertFalse(heartbeat.isOwnershipLost());
        } finally {
            provider.release.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void renewalIsNotBlockedByProtectedWrites() throws Exception {
        // Run twice back-to-back; a 1s heartbeat must survive the whole run and the
        // guarded writes themselves must not starve renewal or deadlock.
        provider.release.countDown();
        Map<String, Object> first = ingestionService.runIngestion("MANUAL");
        assertEquals("SUCCESS", first.get("status"));

        Map<String, Object> second = ingestionService.runIngestion("MANUAL");
        assertEquals("SUCCESS", second.get("status"));
        assertFalse(heartbeat.isOwnershipLost(), heartbeat.failureReason());
    }
}
