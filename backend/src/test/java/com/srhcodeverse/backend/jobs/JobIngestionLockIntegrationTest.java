package com.srhcodeverse.backend.jobs;

import com.srhcodeverse.backend.jobs.entity.JobIngestionLock;
import com.srhcodeverse.backend.jobs.entity.JobIngestionRun;
import com.srhcodeverse.backend.jobs.repository.JobIngestionLockRepository;
import com.srhcodeverse.backend.jobs.repository.JobIngestionRunRepository;
import com.srhcodeverse.backend.jobs.service.DatabaseClock;
import com.srhcodeverse.backend.jobs.service.IngestionLeaseHeartbeat;
import com.srhcodeverse.backend.jobs.service.JobIngestionLockService;
import com.srhcodeverse.backend.jobs.service.JobIngestionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;

/** Multi-instance contention and crash recovery for the database-backed ingestion lock. */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:joblock;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=job-lock-test-secret-key-at-least-32-bytes",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=job-lock-hmac-secret-at-least-32-bytes",
        "job.ingestion.enabled=true",
        "job.ingestion.feed-urls="
})
class JobIngestionLockIntegrationTest {

    private static final String LOCK = JobIngestionLockService.INGESTION_LOCK;
    private String uniqueLock;

    @MockitoSpyBean private JobIngestionLockService lockService;
    @MockitoSpyBean private IngestionLeaseHeartbeat heartbeat;
    @Autowired private JobIngestionLockRepository lockRepository;
    @MockitoSpyBean private JobIngestionRunRepository runRepository;
    @Autowired private JobIngestionService ingestionService;
    @Autowired private DatabaseClock databaseClock;
    @Autowired private DataSource dataSource;

    @BeforeEach
    void clean() {
        lockRepository.deleteAll();
        uniqueLock = "test-lock-" + java.util.UUID.randomUUID();
    }

    @Test
    void lockIsExclusiveAndReleased() {
        Optional<String> first = lockService.acquire(uniqueLock);
        assertTrue(first.isPresent());
        assertTrue(lockService.acquire(uniqueLock).isEmpty());

        lockService.release(uniqueLock, first.get());
        Optional<String> second = lockService.acquire(uniqueLock);
        assertTrue(second.isPresent());
        assertNotEquals(first.get(), second.get());
        lockService.release(uniqueLock, second.get());
    }

    @Test
    void onlyTheOwnerCanRelease() {
        String owner = lockService.acquire(uniqueLock).orElseThrow();
        lockService.release(uniqueLock, "someone-else");
        assertTrue(lockService.acquire(uniqueLock).isEmpty());
        lockService.release(uniqueLock, owner);
        assertTrue(lockService.acquire(uniqueLock).isPresent());
    }

    @Test
    void expiredLeaseIsRecoveredAfterACrash() {
        String crashedOwner = lockService.acquire(uniqueLock).orElseThrow();
        JobIngestionLock lock = lockRepository.findById(uniqueLock).orElseThrow();
        lock.setExpiresAt(databaseClock.now().minusMinutes(1));
        lockRepository.save(lock);
        LocalDateTime beforeTakeover = databaseClock.now();

        Optional<String> recovered = lockService.acquire(uniqueLock);
        assertTrue(recovered.isPresent());
        assertNotEquals(crashedOwner, recovered.get());

        JobIngestionLock recoveredLock = lockRepository.findById(uniqueLock).orElseThrow();
        assertEquals(recovered.get(), recoveredLock.getOwnerId());
        assertFalse(recoveredLock.getAcquiredAt().isBefore(beforeTakeover.minusSeconds(5)),
                "Takeover must use the database clock");
        assertEquals(Duration.ofMinutes(15),
                Duration.between(recoveredLock.getAcquiredAt(), recoveredLock.getExpiresAt()));
        lockService.release(uniqueLock, recovered.get());
    }

    @Test
    void concurrentAcquireHasExactlyOneWinner() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            for (int race = 0; race < 20; race++) {
                String raceLock = "test-lock-race-" + java.util.UUID.randomUUID();
                List<Callable<Boolean>> tasks = List.of(
                        () -> lockService.acquire(raceLock).isPresent(),
                        () -> lockService.acquire(raceLock).isPresent(),
                        () -> lockService.acquire(raceLock).isPresent());
                List<Future<Boolean>> futures = executor.invokeAll(tasks);
                int winners = 0;
                for (Future<Boolean> future : futures) {
                    if (future.get(20, TimeUnit.SECONDS)) winners++;
                }
                assertEquals(1, winners, "Race " + race + " must have exactly one winner");
                lockRepository.deleteById(raceLock);
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void ingestionIsRejectedWhileTheLockIsHeld() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        try {
            ResponseStatusException conflict = assertThrows(ResponseStatusException.class,
                    () -> ingestionService.runIngestion("MANUAL"));
            assertEquals(409, conflict.getStatusCode().value());
        } finally {
            lockService.release(LOCK, owner);
        }
    }

    /** L1 Test A: a failure before the run row is saved must not leak the acquired lock. */
    @Test
    void initialRunSaveFailureStillReleasesTheLock() {
        runRepository.deleteAll();
        RuntimeException saveFailure = new IllegalStateException("run row save failed");
        doThrow(saveFailure).when(runRepository).save(any(JobIngestionRun.class));

        ResponseStatusException failure = assertThrows(ResponseStatusException.class,
                () -> ingestionService.runIngestion("MANUAL"));

        assertEquals(500, failure.getStatusCode().value());
        assertSame(saveFailure, failure.getCause(), "The original save failure must be preserved as the cause");
        assertEquals(0, runRepository.count(), "No orphan RUNNING run row may be created");

        Optional<String> reacquired = lockService.acquire(LOCK);
        assertTrue(reacquired.isPresent(), "The lock must be released after an initial run-save failure");
        lockService.release(LOCK, reacquired.get());
    }

    /** L1 Test B: a release failure is suppressed and never replaces the ingestion failure. */
    @Test
    void cleanupFailureDoesNotMaskThePrimaryFailure() {
        runRepository.deleteAll();
        RuntimeException bodyFailure = new IllegalStateException("ingestion body failed");
        RuntimeException releaseFailure = new IllegalStateException("lock release failed");
        // Let the initial insert succeed; fail the final status save.
        doThrow(bodyFailure).when(runRepository)
                .save(org.mockito.ArgumentMatchers.<JobIngestionRun>argThat(run -> run.getId() != null));
        doThrow(releaseFailure).when(lockService).release(anyString(), anyString());

        ResponseStatusException failure = assertThrows(ResponseStatusException.class,
                () -> ingestionService.runIngestion("MANUAL"));

        assertEquals(500, failure.getStatusCode().value());
        assertSame(bodyFailure, failure.getCause(), "The primary ingestion failure must stay the cause");
        Throwable primary = failure.getCause();
        assertEquals(1, primary.getSuppressed().length, "The release failure must be suppressed exactly once");
        assertSame(releaseFailure, primary.getSuppressed()[0]);

        // The mocked release did not actually run; clear the row so later tests start clean.
        lockRepository.deleteAll();
    }

    /**
     * 6C-18: when the heartbeat close and the release both fail while the ingestion
     * body has already failed, the original exception stays the cause and both
     * cleanup failures are attached as suppressed, never masking it.
     */
    @Test
    void closeAndReleaseFailuresAreBothSuppressedBehindThePrimaryFailure() {
        runRepository.deleteAll();
        RuntimeException bodyFailure = new IllegalStateException("ingestion body failed");
        RuntimeException closeFailure = new IllegalStateException("heartbeat close failed");
        RuntimeException releaseFailure = new IllegalStateException("lock release failed");
        doThrow(bodyFailure).when(runRepository)
                .save(org.mockito.ArgumentMatchers.<JobIngestionRun>argThat(run -> run.getId() != null));
        doThrow(closeFailure).doCallRealMethod().when(heartbeat).close();
        doThrow(releaseFailure).when(lockService).release(anyString(), anyString());

        ResponseStatusException failure = assertThrows(ResponseStatusException.class,
                () -> ingestionService.runIngestion("MANUAL"));

        assertEquals(500, failure.getStatusCode().value());
        assertSame(bodyFailure, failure.getCause(), "The primary ingestion failure must stay the cause");
        Throwable primary = failure.getCause();
        assertEquals(2, primary.getSuppressed().length, "Both cleanup failures must be suppressed");
        assertTrue(java.util.Arrays.asList(primary.getSuppressed()).contains(closeFailure),
                "The heartbeat close failure must be suppressed");
        assertTrue(java.util.Arrays.asList(primary.getSuppressed()).contains(releaseFailure),
                "The lock release failure must be suppressed");

        // Restore the real close (the stub's second behaviour) so no heartbeat leaks.
        heartbeat.close();
        lockRepository.deleteAll();
    }

    /** Defect 4: a heartbeat close failure must not prevent the owner-conditional release. */
    @Test
    void heartbeatCloseFailureStillReleasesTheLock() {
        doThrow(new IllegalStateException("heartbeat close failed"))
                .doCallRealMethod()
                .when(heartbeat).close();

        Map<String, Object> result;
        try {
            result = ingestionService.runIngestion("MANUAL");
        } finally {
            // The first close() above was stubbed to fail; this second call runs the
            // real barrier so the heartbeat executor is stopped before later tests.
            heartbeat.close();
        }

        assertEquals("SUCCESS", result.get("status"));
        Optional<String> reacquired = lockService.acquire(LOCK);
        assertTrue(reacquired.isPresent(),
                "The lock must be released even when heartbeat.close() throws");
        lockService.release(LOCK, reacquired.get());
    }

    /** L1 Test C: the normal success path still releases the lock. */
    @Test
    void successfulIngestionReleasesTheLock() {
        runRepository.deleteAll();

        Map<String, Object> result = ingestionService.runIngestion("MANUAL");

        assertEquals("SUCCESS", result.get("status"));
        assertTrue(runRepository.existsByStatus("SUCCESS"));
        Optional<String> reacquired = lockService.acquire(LOCK);
        assertTrue(reacquired.isPresent(), "The lock must be released after a successful run");
        lockService.release(LOCK, reacquired.get());
    }

    /** L2: the lock clock reads the database and keeps sub-second precision. */
    @Test
    void databaseClockUsesDatabaseTimeAndKeepsSubSecondPrecision() throws Exception {
        LocalDateTime fromClock = databaseClock.now();
        Instant fromJdbc;
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("select localtimestamp(6)")) {
            result.next();
            fromJdbc = result.getTimestamp(1).toInstant();
        }
        assertNotNull(fromClock);
        assertNotNull(fromJdbc);
        Instant clockInstant = fromClock.atZone(ZoneId.systemDefault()).toInstant();
        assertTrue(Duration.between(clockInstant, fromJdbc).abs().compareTo(Duration.ofSeconds(5)) <= 0,
                "Clock must come from the database");

        boolean sawSubSecond = false;
        for (int i = 0; i < 5; i++) {
            if (databaseClock.now().getNano() != 0) {
                sawSubSecond = true;
                break;
            }
        }
        assertTrue(sawSubSecond, "Database clock must preserve sub-second precision");
    }

    /** L2: the default lease stays 15 minutes and its timestamps come from the database. */
    @Test
    void acquisitionUsesDatabaseTimeAndDefaultLease() {
        String owner = lockService.acquire(uniqueLock).orElseThrow();
        JobIngestionLock lock = lockRepository.findById(uniqueLock).orElseThrow();
        assertEquals(Duration.ofMinutes(15),
                Duration.between(lock.getAcquiredAt(), lock.getExpiresAt()));
        assertTrue(Duration.between(lock.getAcquiredAt(), databaseClock.now()).abs()
                        .compareTo(Duration.ofSeconds(5)) <= 0,
                "acquiredAt must come from the database clock");
        lockService.release(uniqueLock, owner);
    }

    /** L2: correct-owner renewal is based on the database clock. */
    @Test
    void correctOwnerRenewalExtendsLeaseUsingDatabaseTime() {
        String owner = lockService.acquire(uniqueLock).orElseThrow();
        JobIngestionLock before = lockRepository.findById(uniqueLock).orElseThrow();
        LocalDateTime beforeRenew = databaseClock.now();

        assertTrue(lockService.renew(uniqueLock, owner));

        LocalDateTime afterRenew = databaseClock.now();
        JobIngestionLock after = lockRepository.findById(uniqueLock).orElseThrow();
        assertTrue(after.getExpiresAt().isAfter(before.getExpiresAt()));
        assertEquals(owner, after.getOwnerId());
        assertFalse(after.getExpiresAt().isBefore(beforeRenew.plus(Duration.ofMinutes(15))));
        assertFalse(after.getExpiresAt().isAfter(afterRenew.plus(Duration.ofMinutes(15))));
        lockService.release(uniqueLock, owner);
    }

    /** Defect 1: a wrong owner can never renew, even with a valid lease. */
    @Test
    void wrongOwnerCannotRenew() {
        String owner = lockService.acquire(uniqueLock).orElseThrow();
        JobIngestionLock before = lockRepository.findById(uniqueLock).orElseThrow();
        try {
            assertFalse(lockService.renew(uniqueLock, "not-the-owner"));
            JobIngestionLock after = lockRepository.findById(uniqueLock).orElseThrow();
            assertEquals(owner, after.getOwnerId());
            assertEquals(before.getExpiresAt(), after.getExpiresAt());
        } finally {
            lockService.release(uniqueLock, owner);
        }
    }

    /** Defect 1: an already-expired lease must not be renewable. */
    @Test
    void expiredLeaseCannotRenew() {
        String owner = lockService.acquire(uniqueLock).orElseThrow();
        expireLease();
        JobIngestionLock expired = lockRepository.findById(uniqueLock).orElseThrow();
        assertFalse(lockService.renew(uniqueLock, owner),
                "An expired lease must not be renewable");
        JobIngestionLock after = lockRepository.findById(uniqueLock).orElseThrow();
        assertEquals(expired.getExpiresAt(), after.getExpiresAt(),
                "A rejected renewal must not move the expiry");
        lockRepository.deleteById(uniqueLock);
    }

    /** Defect 1: a released lease must not be resurrected by a late heartbeat. */
    @Test
    void releasedLeaseCannotRenew() {
        String owner = lockService.acquire(uniqueLock).orElseThrow();
        lockService.release(uniqueLock, owner);
        JobIngestionLock released = lockRepository.findById(uniqueLock).orElseThrow();

        assertFalse(lockService.renew(uniqueLock, owner),
                "A released lease must not be renewable");

        JobIngestionLock after = lockRepository.findById(uniqueLock).orElseThrow();
        assertEquals(released.getExpiresAt(), after.getExpiresAt(),
                "A late renewal must not extend a released lease");
        lockRepository.deleteById(uniqueLock);
    }

    /** Defect 1: the new owner can renew normally after a takeover. */
    @Test
    void newOwnerCanRenewAfterTakeover() {
        String first = lockService.acquire(uniqueLock).orElseThrow();
        expireLease();
        String second = lockService.acquire(uniqueLock).orElseThrow();
        JobIngestionLock before = lockRepository.findById(uniqueLock).orElseThrow();

        assertTrue(lockService.renew(uniqueLock, second));

        JobIngestionLock after = lockRepository.findById(uniqueLock).orElseThrow();
        assertEquals(second, after.getOwnerId());
        assertTrue(after.getExpiresAt().isAfter(before.getExpiresAt()));
        lockService.release(uniqueLock, second);
        assertNotEquals(first, second);
    }

    /** L2: a stale owner cannot renew or move the new owner's lease. */
    @Test
    void staleOwnerRenewalFailsAfterTakeover() {
        String first = lockService.acquire(uniqueLock).orElseThrow();
        expireLease();
        String second = lockService.acquire(uniqueLock).orElseThrow();
        JobIngestionLock before = lockRepository.findById(uniqueLock).orElseThrow();

        assertFalse(lockService.renew(uniqueLock, first));

        JobIngestionLock after = lockRepository.findById(uniqueLock).orElseThrow();
        assertEquals(second, after.getOwnerId());
        assertEquals(before.getExpiresAt(), after.getExpiresAt());
        lockService.release(uniqueLock, second);
    }

    /** L2: a stale release after takeover is a no-op and cannot free the new lease. */
    @Test
    void staleOwnerReleaseAfterTakeoverDoesNotAffectNewOwner() {
        String first = lockService.acquire(uniqueLock).orElseThrow();
        expireLease();
        String second = lockService.acquire(uniqueLock).orElseThrow();
        JobIngestionLock before = lockRepository.findById(uniqueLock).orElseThrow();

        lockService.release(uniqueLock, first);

        JobIngestionLock after = lockRepository.findById(uniqueLock).orElseThrow();
        assertEquals(second, after.getOwnerId());
        assertEquals(before.getExpiresAt(), after.getExpiresAt());
        assertTrue(lockService.acquire(uniqueLock).isEmpty(), "New owner's lease must still block others");

        lockService.release(uniqueLock, second);
        Optional<String> reacquired = lockService.acquire(uniqueLock);
        assertTrue(reacquired.isPresent());
        lockService.release(uniqueLock, reacquired.get());
    }

    private void expireLease() {
        JobIngestionLock lock = lockRepository.findById(uniqueLock).orElseThrow();
        lock.setExpiresAt(databaseClock.now().minusMinutes(1));
        lockRepository.save(lock);
    }
}
