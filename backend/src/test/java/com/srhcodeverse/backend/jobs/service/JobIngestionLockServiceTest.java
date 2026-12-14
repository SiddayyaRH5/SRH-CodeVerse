package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.jobs.repository.JobIngestionLockRepository;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/** L2: lease configuration validation. */
class JobIngestionLockServiceTest {

    private final JobIngestionLockRepository repository = mock(JobIngestionLockRepository.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final DatabaseClock clock = () -> LocalDateTime.of(2026, 1, 1, 0, 0);

    @Test
    void rejectsZeroLease() {
        assertThrows(IllegalArgumentException.class,
                () -> new JobIngestionLockService(repository, transactionManager, clock, Duration.ZERO));
    }

    @Test
    void rejectsNegativeLease() {
        assertThrows(IllegalArgumentException.class,
                () -> new JobIngestionLockService(repository, transactionManager, clock, Duration.ofSeconds(-1)));
    }

    @Test
    void rejectsNullLease() {
        assertThrows(IllegalArgumentException.class,
                () -> new JobIngestionLockService(repository, transactionManager, clock, null));
    }

    @Test
    void acceptsPositiveLease() {
        assertDoesNotThrow(() ->
                new JobIngestionLockService(repository, transactionManager, clock, Duration.ofMinutes(15)));
    }
}
