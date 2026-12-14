package com.srhcodeverse.backend.jobs;

import com.srhcodeverse.backend.jobs.entity.JobIngestionLock;
import com.srhcodeverse.backend.jobs.repository.JobIngestionLockRepository;
import com.srhcodeverse.backend.jobs.service.DatabaseClock;
import com.srhcodeverse.backend.jobs.service.JobIngestionLockService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** L2: the configured lease is applied to acquisition and renewal. */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:jobleaseconfig;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=job-lease-test-secret-key-at-least-32-bytes",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=job-lease-hmac-secret-at-least-32-bytes",
        "job.ingestion.feed-urls=",
        "job.ingestion.lock.lease=PT2M",
        // A 2-minute lease requires a heartbeat shorter than 2 minutes; the
        // production default (5 minutes) is intentionally invalid for this lease.
        "job.ingestion.lock.heartbeat=PT1M"
})
class JobIngestionLockLeaseConfigIntegrationTest {

    private static final String LOCK = "configured-lease-lock";
    private static final Duration CONFIGURED_LEASE = Duration.ofMinutes(2);

    @Autowired private JobIngestionLockService lockService;
    @Autowired private JobIngestionLockRepository lockRepository;
    @Autowired private DatabaseClock databaseClock;

    @BeforeEach
    void clean() {
        lockRepository.deleteAll();
    }

    @Test
    void configuredLeaseIsAppliedToAcquisition() {
        String owner = lockService.acquire(LOCK).orElseThrow();

        JobIngestionLock lock = lockRepository.findById(LOCK).orElseThrow();
        assertEquals(CONFIGURED_LEASE,
                Duration.between(lock.getAcquiredAt(), lock.getExpiresAt()));
        assertTrue(Duration.between(lock.getAcquiredAt(), databaseClock.now()).abs()
                        .compareTo(Duration.ofSeconds(5)) <= 0,
                "acquiredAt must come from the database clock");
        lockService.release(LOCK, owner);
    }

    @Test
    void configuredLeaseIsAppliedToRenewal() {
        String owner = lockService.acquire(LOCK).orElseThrow();
        LocalDateTime beforeRenew = databaseClock.now();

        assertTrue(lockService.renew(LOCK, owner));

        LocalDateTime afterRenew = databaseClock.now();
        JobIngestionLock lock = lockRepository.findById(LOCK).orElseThrow();
        assertFalse(lock.getExpiresAt().isBefore(beforeRenew.plus(CONFIGURED_LEASE)));
        assertFalse(lock.getExpiresAt().isAfter(afterRenew.plus(CONFIGURED_LEASE)));
        lockService.release(LOCK, owner);
    }
}
