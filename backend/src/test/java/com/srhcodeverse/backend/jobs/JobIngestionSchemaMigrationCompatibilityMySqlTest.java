package com.srhcodeverse.backend.jobs;

import com.srhcodeverse.backend.jobs.entity.EmploymentType;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.entity.WorkArrangement;
import com.srhcodeverse.backend.jobs.repository.JobIngestionLockRepository;
import com.srhcodeverse.backend.jobs.repository.JobPostingRepository;
import com.srhcodeverse.backend.jobs.service.DatabaseClock;
import com.srhcodeverse.backend.jobs.service.JobIngestionLockService;
import com.srhcodeverse.backend.jobs.service.JobIngestionWriteService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Boots the real application against a MySQL 8.4 database that was first migrated
 * by Flyway V1, then completed by Hibernate for non-ingestion tables. Proves the
 * migrated ingestion schema is entity/repository compatible and supports real lock
 * + protected-write flows.
 */
@SpringBootTest
@Testcontainers
@TestPropertySource(properties = {
        "jwt.secret=migration-compat-secret-key-at-least-32b",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=migration-compat-hmac-secret-at-least-32b",
        "job.ingestion.feed-urls=",
        // Flyway already ran programmatically; Hibernate completes non-ingestion tables.
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=update"
})
class JobIngestionSchemaMigrationCompatibilityMySqlTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("srh_mig_compat")
            .withUsername("test")
            .withPassword("test");

    @BeforeAll
    static void migrateFirst() {
        assertTrue(MYSQL.isRunning());
        Flyway.configure()
                .dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
                .locations("classpath:db/migration/mysql")
                .load()
                .migrate();
    }

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
    }

    @Autowired private JobIngestionLockService lockService;
    @Autowired private JobIngestionLockRepository lockRepository;
    @Autowired private JobIngestionWriteService writeService;
    @Autowired private JobPostingRepository jobPostingRepository;
    @Autowired private DatabaseClock databaseClock;
    @Autowired private DataSource dataSource;

    @Test
    void migratedSchemaSupportsLockAndProtectedWriteFlow() throws Exception {
        try (Connection c = dataSource.getConnection()) {
            String version = query(c, "select version()");
            assertTrue(version.startsWith("8.4"), "Expected MySQL 8.4, got " + version);
            assertEquals("InnoDB", query(c,
                    "select engine from information_schema.tables where table_schema = database() and table_name='job_ingestion_locks'"));
            assertEquals("InnoDB", query(c,
                    "select engine from information_schema.tables where table_schema = database() and table_name='job_ingestion_runs'"));
            assertEquals("1", query(c,
                    "select count(*) from flyway_schema_history where version='1' and success=1"));
            // End-state guard: unique dedupe_key index must exist before ingestion.
            // On a fresh DB V1 may skip it when job_postings didn't exist yet; Hibernate
            // then creates it from the entity. Either provenance is acceptable.
            assertTrue(Integer.parseInt(query(c,
                    "select count(*) from information_schema.statistics where table_schema = database() "
                            + "and table_name='job_postings' and column_name='dedupe_key' and non_unique=0")) >= 1,
                    "dedupe_key must have a unique index");
        }

        // Lock repository/service compatibility on the migrated table.
        String lockName = JobIngestionLockService.INGESTION_LOCK;
        Optional<String> owner = lockService.acquire(lockName);
        assertTrue(owner.isPresent(), "acquire must work on migrated schema");
        try {
            assertTrue(lockService.renew(lockName, owner.get()));
            assertTrue(lockRepository.findById(lockName).isPresent());
            assertNotNull(databaseClock.now());

            // Protected write path (uses lock row + job posting upsert) against migrated schema.
            String dedupeKey = "dedupe-migration-" + UUID.randomUUID();
            JobIngestionWriteService.JobWriteResult result = writeService.persistJob(
                    owner.get(),
                    dedupeKey,
                    () -> posting("Migration-safe title", dedupeKey),
                    existing -> {
                        existing.setTitle("updated");
                        return true;
                    });
            assertEquals(JobIngestionWriteService.JobWriteOutcome.INSERTED, result.outcome());
            assertTrue(jobPostingRepository.findByDedupeKey(dedupeKey).isPresent());

            // A duplicate write must update in place (same dedupe key) on migrated schema.
            JobIngestionWriteService.JobWriteResult dup = writeService.persistJob(
                    owner.get(),
                    dedupeKey,
                    () -> posting("other", dedupeKey),
                    existing -> {
                        existing.setTitle("updated-after-dup");
                        return true;
                    });
            assertEquals(JobIngestionWriteService.JobWriteOutcome.DUPLICATE, dup.outcome());
            assertEquals("updated-after-dup", jobPostingRepository.findByDedupeKey(dedupeKey).orElseThrow().getTitle());
        } finally {
            lockService.release(lockName, owner.get());
        }

        Optional<String> reacquired = lockService.acquire(lockName);
        assertTrue(reacquired.isPresent(), "released lock must be re-acquirable");
        lockService.release(lockName, reacquired.get());
    }

    private static JobPosting posting(String title, String dedupeKey) {
        LocalDateTime now = LocalDateTime.now();
        String url = "https://example.test/jobs/" + dedupeKey;
        return JobPosting.builder()
                .title(title)
                .companyName("Acme")
                .description("desc")
                .employmentType(EmploymentType.FULL_TIME)
                .workArrangement(WorkArrangement.ON_SITE)
                .location("Bengaluru")
                .status(JobStatus.PUBLISHED)
                .createdAt(now)
                .publishedAt(now)
                .sourceName("test")
                .sourceUrl(url)
                .canonicalUrl(url)
                .dedupeKey(dedupeKey)
                .discoveredAt(now)
                .expiresAt(now.plusDays(14))
                .build();
    }

    private static String query(Connection c, String sql) throws Exception {
        try (ResultSet rs = c.createStatement().executeQuery(sql)) {
            assertTrue(rs.next());
            return rs.getString(1);
        }
    }
}
