package com.srhcodeverse.backend.jobs;

import com.srhcodeverse.backend.jobs.entity.JobIngestionLock;
import com.srhcodeverse.backend.jobs.repository.JobIngestionLockRepository;
import com.srhcodeverse.backend.jobs.service.JobIngestionLockService;
import com.srhcodeverse.backend.jobs.service.JobIngestionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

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
        "job.ingestion.feed-urls="
})
class JobIngestionLockIntegrationTest {

    private static final String LOCK = JobIngestionLockService.INGESTION_LOCK;
    private String uniqueLock;

    @Autowired private JobIngestionLockService lockService;
    @Autowired private JobIngestionLockRepository lockRepository;
    @Autowired private JobIngestionService ingestionService;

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
        lock.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        lockRepository.save(lock);

        Optional<String> recovered = lockService.acquire(uniqueLock);
        assertTrue(recovered.isPresent());
        assertNotEquals(crashedOwner, recovered.get());
    }

    @Test
    void concurrentAcquireHasExactlyOneWinner() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            List<Callable<Boolean>> tasks = List.of(
                    () -> lockService.acquire(uniqueLock).isPresent(),
                    () -> lockService.acquire(uniqueLock).isPresent(),
                    () -> lockService.acquire(uniqueLock).isPresent());
            List<Future<Boolean>> futures = executor.invokeAll(tasks);
            int winners = 0;
            for (Future<Boolean> future : futures) {
                if (future.get(20, TimeUnit.SECONDS)) winners++;
            }
            assertEquals(1, winners);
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
}
