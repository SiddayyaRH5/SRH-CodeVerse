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
import com.srhcodeverse.backend.jobs.service.JobExpiryService;
import com.srhcodeverse.backend.jobs.service.JobIngestionLockService;
import com.srhcodeverse.backend.jobs.service.JobIngestionOwnershipException;
import com.srhcodeverse.backend.jobs.service.JobIngestionWriteService;
import com.srhcodeverse.backend.jobs.service.JobIngestionWriteService.JobWriteOutcome;
import com.srhcodeverse.backend.jobs.service.JobIngestionWriteService.JobWriteResult;
import com.srhcodeverse.backend.jobs.service.JobIngestionWriteService.RunCompletion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deterministic L4 verification: every guarded write must validate ownership and
 * lease inside the same short transaction as the write itself.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:jobwriteservice;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=job-write-test-secret-key-at-least-32-bytes",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=job-write-hmac-secret-at-least-32-bytes",
        "job.ingestion.feed-urls="
})
class JobIngestionWriteServiceIntegrationTest {

    private static final String LOCK = JobIngestionLockService.INGESTION_LOCK;

    @Autowired private JobIngestionLockService lockService;
    @Autowired private JobIngestionWriteService writeService;
    @Autowired private JobIngestionLockRepository lockRepository;
    @Autowired private JobIngestionRunRepository runRepository;
    @Autowired private JobPostingRepository jobPostingRepository;
    @Autowired private JobExpiryService expiryService;
    @Autowired private DatabaseClock databaseClock;

    @BeforeEach
    void clean() {
        lockRepository.deleteAll();
        runRepository.deleteAll();
        jobPostingRepository.deleteAll();
    }

    // 1. Valid owner successfully persists a job.
    @Test
    void validOwnerPersistsRunAndJob() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            JobIngestionRun run = writeService.startRun(owner, "MANUAL");
            assertNotNull(run.getId());
            assertEquals("RUNNING", run.getStatus());

            JobWriteResult result = writeService.persistJob(owner, "key-1",
                    () -> posting("Java Developer", "key-1"), job -> false);

            assertEquals(JobWriteOutcome.INSERTED, result.outcome());
            assertTrue(jobPostingRepository.existsByDedupeKey("key-1"));
            assertEquals(1, jobPostingRepository.count());
        } finally {
            lockService.release(LOCK, owner);
        }
    }

    // 2. Wrong owner is rejected and nothing is written.
    @Test
    void wrongOwnerIsRejected() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            assertThrows(JobIngestionOwnershipException.class,
                    () -> writeService.startRun("a-different-worker", "MANUAL"));
            assertEquals(0, runRepository.count(), "A rejected write must not create a run row");
        } finally {
            lockService.release(LOCK, owner);
        }
    }

    // 3. Missing lock row is rejected.
    @Test
    void missingLockRowIsRejected() {
        assertThrows(JobIngestionOwnershipException.class,
                () -> writeService.startRun("any-owner", "MANUAL"));
        assertEquals(0, runRepository.count());
    }

    // 4. Expired lease is rejected even when the owner string still matches.
    @Test
    void expiredLeaseIsRejected() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        expireLease();
        assertThrows(JobIngestionOwnershipException.class,
                () -> writeService.startRun(owner, "MANUAL"));
        assertEquals(0, runRepository.count());
    }

    // 7. A stale worker cannot update an existing job after takeover.
    @Test
    void staleWorkerCannotUpdateExistingJob() {
        String firstOwner = lockService.acquire(LOCK).orElseThrow();
        writeService.persistJob(firstOwner, "key-update",
                () -> posting("Original title", "key-update"), job -> false);

        expireLease();
        String secondOwner = lockService.acquire(LOCK).orElseThrow();

        assertThrows(JobIngestionOwnershipException.class,
                () -> writeService.persistJob(firstOwner, "key-update",
                        () -> posting("Should never exist", "key-update"),
                        job -> {
                            job.setTitle("STALE OVERWRITE");
                            return true;
                        }));

        assertEquals("Original title",
                jobPostingRepository.findByDedupeKey("key-update").orElseThrow().getTitle());

        // The current owner can still update the same record.
        JobWriteResult updated = writeService.persistJob(secondOwner, "key-update",
                () -> posting("Should never exist", "key-update"),
                job -> {
                    job.setTitle("Updated by current owner");
                    return true;
                });
        assertEquals(JobWriteOutcome.DUPLICATE, updated.outcome());
        assertTrue(updated.changed());
        assertEquals("Updated by current owner",
                jobPostingRepository.findByDedupeKey("key-update").orElseThrow().getTitle());
        lockService.release(LOCK, secondOwner);
    }

    // 8. A stale worker cannot insert a new job after takeover.
    @Test
    void staleWorkerCannotInsertNewJob() {
        String firstOwner = lockService.acquire(LOCK).orElseThrow();
        expireLease();
        String secondOwner = lockService.acquire(LOCK).orElseThrow();

        assertThrows(JobIngestionOwnershipException.class,
                () -> writeService.persistJob(firstOwner, "key-stale-insert",
                        () -> posting("Stale insert", "key-stale-insert"), job -> false));

        assertEquals(0, jobPostingRepository.count(), "A stale worker must not insert a job");
        lockService.release(LOCK, secondOwner);
    }

    // 9. A stale worker cannot mark a run SUCCESS or overwrite its state.
    @Test
    void staleWorkerCannotMarkRunSuccess() {
        String firstOwner = lockService.acquire(LOCK).orElseThrow();
        JobIngestionRun run = writeService.startRun(firstOwner, "MANUAL");

        expireLease();
        String secondOwner = lockService.acquire(LOCK).orElseThrow();

        assertThrows(JobIngestionOwnershipException.class,
                () -> writeService.completeRun(firstOwner, run.getId(),
                        new RunCompletion("SUCCESS", 1, 1, 0, 0, "[]")));

        JobIngestionRun after = runRepository.findById(run.getId()).orElseThrow();
        assertEquals("RUNNING", after.getStatus());
        assertNull(after.getFinishedAt());
        lockService.release(LOCK, secondOwner);
    }

    // 10. A write that fails inside the protected transaction is rolled back.
    @Test
    void writeFailureRollsBackTheProtectedTransaction() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            writeService.persistJob(owner, "key-rollback",
                    () -> posting("Original title", "key-rollback"), job -> false);

            assertThrows(IllegalStateException.class,
                    () -> writeService.persistJob(owner, "key-rollback",
                            () -> posting("unused", "key-rollback"),
                            job -> {
                                job.setTitle("MUST BE ROLLED BACK");
                                throw new IllegalStateException("simulated write failure");
                            }));

            assertEquals("Original title",
                    jobPostingRepository.findByDedupeKey("key-rollback").orElseThrow().getTitle());
        } finally {
            lockService.release(LOCK, owner);
        }
    }

    // 11. Duplicate handling remains correct and the mutator runs inside the tx.
    @Test
    void duplicateHandlingUpdatesInPlaceInsideATransaction() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            writeService.persistJob(owner, "key-duplicate",
                    () -> posting("Original title", "key-duplicate"), job -> false);

            AtomicBoolean transactionActiveDuringMutation = new AtomicBoolean(false);
            JobWriteResult duplicate = writeService.persistJob(owner, "key-duplicate",
                    () -> posting("unused", "key-duplicate"),
                    job -> {
                        transactionActiveDuringMutation.set(
                                TransactionSynchronizationManager.isActualTransactionActive());
                        job.setTitle("Duplicate updated title");
                        job.setDescription("Updated description");
                        return true;
                    });

            assertEquals(JobWriteOutcome.DUPLICATE, duplicate.outcome());
            assertTrue(duplicate.changed());
            assertTrue(transactionActiveDuringMutation.get(),
                    "The duplicate mutator must run inside the ownership-guarded transaction");
            assertEquals(1, jobPostingRepository.count());
            JobPosting saved = jobPostingRepository.findByDedupeKey("key-duplicate").orElseThrow();
            assertEquals("Duplicate updated title", saved.getTitle());
            assertEquals("Updated description", saved.getDescription());
        } finally {
            lockService.release(LOCK, owner);
        }
    }

    // Defect 3: a committed EXPIRED transition cannot be revived by a stale ingestion update.
    @Test
    void expiredJobCannotBeRevivedByIngestionUpdate() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            JobPosting job = posting("Original title", "key-expired");
            job.setExpiresAt(databaseClock.now().minusDays(1));
            writeService.persistJob(owner, "key-expired", () -> job, existing -> false);

            assertEquals(1, expiryService.expireStaleJobs());

            JobWriteResult result = writeService.persistJob(owner, "key-expired",
                    () -> posting("unused", "key-expired"),
                    existing -> {
                        existing.setTitle("REVIVED BY STALE INGESTION");
                        return true;
                    });

            assertEquals(JobWriteOutcome.DUPLICATE, result.outcome());
            assertFalse(result.changed(), "An EXPIRED job must not be mutated by ingestion");
            JobPosting after = jobPostingRepository.findByDedupeKey("key-expired").orElseThrow();
            assertEquals(JobStatus.EXPIRED, after.getStatus());
            assertEquals("Original title", after.getTitle());
        } finally {
            lockService.release(LOCK, owner);
        }
    }

    // Defect 3: a still-published job keeps accepting legitimate ingestion updates.
    @Test
    void publishedJobStillReceivesLegitimateIngestionUpdates() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            JobPosting job = posting("Original title", "key-live");
            writeService.persistJob(owner, "key-live", () -> job, existing -> false);

            JobWriteResult result = writeService.persistJob(owner, "key-live",
                    () -> posting("unused", "key-live"),
                    existing -> {
                        existing.setTitle("Legitimate update");
                        return true;
                    });

            assertTrue(result.changed());
            JobPosting after = jobPostingRepository.findByDedupeKey("key-live").orElseThrow();
            assertEquals(JobStatus.PUBLISHED, after.getStatus());
            assertEquals("Legitimate update", after.getTitle());
        } finally {
            lockService.release(LOCK, owner);
        }
    }

    // 6a. Two concurrent writers with the same dedupe key commit only one insert.
    @Test
    void twoConcurrentWritersCannotBothInsertTheSameJob() throws Exception {
        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            CyclicBarrier barrier = new CyclicBarrier(2);
            ExecutorService executor = Executors.newFixedThreadPool(2);
            Callable<JobWriteResult> writer = () -> {
                barrier.await(10, TimeUnit.SECONDS);
                return writeService.persistJob(owner, "key-race",
                        () -> posting("Race title", "key-race"), job -> false);
            };
            try {
                Future<JobWriteResult> first = executor.submit(writer);
                Future<JobWriteResult> second = executor.submit(writer);
                List<JobWriteOutcome> outcomes = List.of(
                        first.get(20, TimeUnit.SECONDS).outcome(),
                        second.get(20, TimeUnit.SECONDS).outcome());
                assertTrue(outcomes.contains(JobWriteOutcome.INSERTED));
                assertTrue(outcomes.contains(JobWriteOutcome.DUPLICATE));
                assertEquals(1, jobPostingRepository.count(),
                        "Exactly one row may be inserted for a dedupe key");
            } finally {
                executor.shutdownNow();
            }
        } finally {
            lockService.release(LOCK, owner);
        }
    }

    // 6b. After takeover only the current owner can commit a protected write.
    @Test
    void onlyCurrentOwnerCanCommitAfterTakeover() {
        String firstOwner = lockService.acquire(LOCK).orElseThrow();
        JobIngestionRun firstRun = writeService.startRun(firstOwner, "MANUAL");

        expireLease();
        String secondOwner = lockService.acquire(LOCK).orElseThrow();

        assertThrows(JobIngestionOwnershipException.class,
                () -> writeService.completeRun(firstOwner, firstRun.getId(),
                        new RunCompletion("SUCCESS", 0, 0, 0, 0, "[]")));
        assertThrows(JobIngestionOwnershipException.class,
                () -> writeService.persistJob(firstOwner, "key-competing",
                        () -> posting("Stale", "key-competing"), job -> false));

        JobIngestionRun secondRun = writeService.startRun(secondOwner, "MANUAL");
        JobWriteResult committed = writeService.persistJob(secondOwner, "key-competing",
                () -> posting("Current owner", "key-competing"), job -> false);

        assertEquals(JobWriteOutcome.INSERTED, committed.outcome());
        assertEquals("RUNNING", runRepository.findById(firstRun.getId()).orElseThrow().getStatus());
        assertEquals("RUNNING", runRepository.findById(secondRun.getId()).orElseThrow().getStatus());
        assertEquals(1, jobPostingRepository.count());
        lockService.release(LOCK, secondOwner);
    }

    // 12b. Ownership validation and the write share one database transaction.
    @Test
    void ownershipCheckAndInsertRunInTheSameTransaction() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            AtomicBoolean transactionActiveDuringInsert = new AtomicBoolean(false);
            writeService.persistJob(owner, "key-tx",
                    () -> {
                        transactionActiveDuringInsert.set(
                                TransactionSynchronizationManager.isActualTransactionActive());
                        return posting("Transactional insert", "key-tx");
                    },
                    job -> false);
            assertTrue(transactionActiveDuringInsert.get(),
                    "The insert factory must run inside the ownership-guarded transaction");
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
