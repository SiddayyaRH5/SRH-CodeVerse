package com.srhcodeverse.backend.jobs;

import com.srhcodeverse.backend.jobs.service.JobIngestionSchemaGuard;
import com.srhcodeverse.backend.jobs.service.JobIngestionService;
import com.srhcodeverse.backend.jobs.source.JobSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:ingestionsafety;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=update",
        "jwt.secret=ingestion-safety-test-secret-key-32b",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=false",
        "job.ingestion.enabled=false",
        "job.expiry.enabled=false",
        "job.ingestion.feed-urls="
})
class JobIngestionActivationSafetyIntegrationTest {

    @TestConfiguration
    static class Stub {
        @Bean
        JobSource stubSource() {
            return new JobSource() {
                @Override
                public String name() {
                    return "stub";
                }

                @Override
                public List<DiscoveredJob> fetch(int limit) {
                    return List.of();
                }
            };
        }
    }

    @Autowired
    private JobIngestionService ingestionService;

    @Autowired
    private JobIngestionSchemaGuard schemaGuard;

    @Autowired
    private DataSource dataSource;

    @Test
    void ingestionDisabledBlocksManualRun() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> ingestionService.runIngestion("MANUAL"));
        assertEquals(503, ex.getStatusCode().value());
        assertTrue(ex.getReason().contains("job.ingestion.enabled=false"));
    }

    @Test
    void schemaGuardDetectsUniqueDedupeIndexWhenPresent() {
        // H2 + Hibernate created the entity table/index; guard should pass.
        assertDoesNotThrow(schemaGuard::assertDedupeKeyUniqueIndexPresent);
    }

    @Test
    void schemaGuardBlocksWhenUniqueDedupeIndexMissing() throws Exception {
        String table = "JOB_POSTINGS_GUARD_TEST";
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            s.execute("DROP TABLE IF EXISTS " + table);
            s.execute("CREATE TABLE " + table + " (ID BIGINT PRIMARY KEY, DEDUPE_KEY VARCHAR(64))");
        }
        // Use a dedicated guard against a datasource by checking the real table name contract.
        // The real guard checks job_postings; simulate missing index by dropping/recreating
        // a temp schema in a separate H2 db through a direct guard instance.
        org.h2.jdbcx.JdbcDataSource ds = new org.h2.jdbcx.JdbcDataSource();
        ds.setURL("jdbc:h2:mem:ingestionmissingidx;DB_CLOSE_DELAY=-1");
        try (Connection c = ds.getConnection(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE JOB_POSTINGS (ID BIGINT PRIMARY KEY, DEDUPE_KEY VARCHAR(64))");
            s.execute("CREATE INDEX IDX_NOT_UNIQUE ON JOB_POSTINGS (DEDUPE_KEY)");
        }
        JobIngestionSchemaGuard missing = new JobIngestionSchemaGuard(ds);
        IllegalStateException ex = assertThrows(IllegalStateException.class, missing::assertDedupeKeyUniqueIndexPresent);
        assertTrue(ex.getMessage().contains("dedupe_key unique index is missing"));

        // When unique index exists, guard passes.
        try (Connection c = ds.getConnection(); Statement s = c.createStatement()) {
            s.execute("DROP INDEX IDX_NOT_UNIQUE");
            s.execute("CREATE UNIQUE INDEX UK_JOB_DEDUPE ON JOB_POSTINGS (DEDUPE_KEY)");
        }
        assertDoesNotThrow(missing::assertDedupeKeyUniqueIndexPresent);
    }
}
