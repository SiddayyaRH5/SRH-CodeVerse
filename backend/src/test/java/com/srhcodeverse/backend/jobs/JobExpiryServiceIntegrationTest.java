package com.srhcodeverse.backend.jobs;

import com.srhcodeverse.backend.jobs.entity.EmploymentType;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.entity.WorkArrangement;
import com.srhcodeverse.backend.jobs.repository.JobPostingRepository;
import com.srhcodeverse.backend.jobs.service.JobExpiryService;
import com.srhcodeverse.backend.jobs.source.JobSourceVerifier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Defect 2/3 verification: provider verification must never run inside a database
 * transaction, and expiry must use a status-guarded conditional update so a
 * concurrent writer's newer state is never overwritten by a stale snapshot.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:jobexpiry;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "jwt.secret=job-expiry-test-secret-key-at-least-32-bytes",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=job-expiry-hmac-secret-at-least-32-bytes",
        "job.ingestion.feed-urls="
})
class JobExpiryServiceIntegrationTest {

    @Autowired private JobExpiryService expiryService;
    @Autowired private JobPostingRepository jobPostingRepository;

    @MockitoBean private JobSourceVerifier verifier;

    @BeforeEach
    void clean() {
        jobPostingRepository.deleteAll();
    }

    @Test
    void providerVerificationRunsOutsideAnyTransaction() {
        AtomicBoolean transactionActive = new AtomicBoolean(true);
        when(verifier.verify(any())).thenAnswer(invocation -> {
            transactionActive.set(TransactionSynchronizationManager.isActualTransactionActive());
            return JobSourceVerifier.State.CLOSED;
        });
        JobPosting job = savePublished("tx-boundary", LocalDateTime.now().minusDays(1));

        int expired = expiryService.expireStaleJobs();

        assertEquals(1, expired);
        assertFalse(transactionActive.get(),
                "Provider verification must run outside a database transaction");
        assertEquals(JobStatus.EXPIRED,
                jobPostingRepository.findById(job.getId()).orElseThrow().getStatus());
    }

    @Test
    void openVerificationKeepsTheJobPublished() {
        when(verifier.verify(any())).thenReturn(JobSourceVerifier.State.OPEN);
        JobPosting job = savePublished("open-keep", LocalDateTime.now().minusDays(1));

        int expired = expiryService.expireStaleJobs();

        assertEquals(0, expired);
        JobPosting after = jobPostingRepository.findById(job.getId()).orElseThrow();
        assertEquals(JobStatus.PUBLISHED, after.getStatus());
        assertEquals("OPEN", after.getLastVerificationResult());
    }

    @Test
    void providerFailureIsTreatedAsUnavailableAndKeepsTheJobPublished() {
        // Simulates a provider timeout/error: the verifier throws instead of returning.
        when(verifier.verify(any())).thenThrow(new RuntimeException("provider timed out"));
        JobPosting job = savePublished("unavailable-keep", LocalDateTime.now().minusDays(1));

        int expired = expiryService.expireStaleJobs();

        assertEquals(0, expired);
        JobPosting after = jobPostingRepository.findById(job.getId()).orElseThrow();
        assertEquals(JobStatus.PUBLISHED, after.getStatus());
        assertEquals("UNAVAILABLE", after.getLastVerificationResult(),
                "A provider error must never expire a valid posting");
    }

    @Test
    void expireIfClosedVerifiesOutsideAnyTransactionAndExpires() {
        AtomicBoolean transactionActive = new AtomicBoolean(true);
        when(verifier.verify(any())).thenAnswer(invocation -> {
            transactionActive.set(TransactionSynchronizationManager.isActualTransactionActive());
            return JobSourceVerifier.State.CLOSED;
        });
        JobPosting job = savePublished("closed-now", LocalDateTime.now().plusDays(5));

        expiryService.expireIfClosed(job.getId());

        assertFalse(transactionActive.get(),
                "Provider verification must run outside a database transaction");
        assertEquals(JobStatus.EXPIRED,
                jobPostingRepository.findById(job.getId()).orElseThrow().getStatus());
    }

    @Test
    void expireIfClosedKeepsAnOpenJobPublished() {
        when(verifier.verify(any())).thenReturn(JobSourceVerifier.State.OPEN);
        JobPosting job = savePublished("open-now", LocalDateTime.now().plusDays(5));

        expiryService.expireIfClosed(job.getId());

        assertEquals(JobStatus.PUBLISHED,
                jobPostingRepository.findById(job.getId()).orElseThrow().getStatus());
    }

    @Test
    void aConcurrentStateChangeIsNotOverwrittenByTheStaleSnapshot() {
        JobPosting job = savePublished("concurrent-change", LocalDateTime.now().minusDays(1));
        when(verifier.verify(any())).thenAnswer(invocation -> {
            // Simulate another writer committing while the transaction-free HTTP check
            // is in flight: the row is expired before the expiry write is attempted.
            JobPosting current = jobPostingRepository.findById(job.getId()).orElseThrow();
            current.setStatus(JobStatus.EXPIRED);
            jobPostingRepository.save(current);
            return JobSourceVerifier.State.OPEN;
        });

        int expired = expiryService.expireStaleJobs();

        assertEquals(0, expired, "The conditional update must not claim a row it did not change");
        assertEquals(JobStatus.EXPIRED,
                jobPostingRepository.findById(job.getId()).orElseThrow().getStatus(),
                "The conditional update must not revive the concurrently expired row");
    }

    private JobPosting savePublished(String dedupeKey, LocalDateTime expiresAt) {
        LocalDateTime now = LocalDateTime.now();
        String url = "https://jobs.example.test/" + dedupeKey;
        JobPosting job = JobPosting.builder()
                .title("Title " + dedupeKey).companyName("Acme").description("Description")
                .employmentType(EmploymentType.FULL_TIME).workArrangement(WorkArrangement.ON_SITE)
                .location("Bengaluru").status(JobStatus.PUBLISHED)
                .createdAt(now).publishedAt(now)
                .sourceName("test").sourceUrl(url).canonicalUrl(url)
                .dedupeKey(dedupeKey)
                .discoveredAt(now).expiresAt(expiresAt)
                .build();
        return jobPostingRepository.save(job);
    }
}
