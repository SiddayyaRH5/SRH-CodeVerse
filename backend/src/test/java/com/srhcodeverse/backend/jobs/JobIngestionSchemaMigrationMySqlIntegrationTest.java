package com.srhcodeverse.backend.jobs;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Phase 6C-19: verifies the versioned Flyway ingestion migration on a disposable
 * MySQL 8.4 database (fresh DB, adoption scenario, and failure behavior).
 */
@Testcontainers
class JobIngestionSchemaMigrationMySqlIntegrationTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("srh_migration")
            .withUsername("test")
            .withPassword("test");

    @Test
    void freshDatabaseMigrationCreatesIngestionSchemaAndHistory() throws Exception {
        try (MySQLContainer<?> db = mysql("srh_fresh")) {
            db.start();
            Flyway flyway = flyway(db);
            var result = flyway.migrate();

            assertEquals(1, result.migrationsExecuted, "Exactly V1 must run on an empty DB");
            assertTrue(result.success);

            try (Connection c = connect(db)) {
                assertMysql84(c);

                assertColumns(c, "job_ingestion_locks", Set.of("lock_name", "owner_id", "acquired_at", "expires_at"));
                assertColumns(c, "job_ingestion_runs", Set.of(
                        "id", "run_id", "trigger_type", "status", "started_at", "finished_at",
                        "discovered", "published", "duplicates", "rejected", "expired",
                        "error_message", "source_stats_json"));

                assertEquals("varchar", columnType(c, "job_ingestion_locks", "lock_name"));
                assertEquals("varchar", columnType(c, "job_ingestion_locks", "owner_id"));
                assertEquals("datetime", columnType(c, "job_ingestion_locks", "acquired_at"));
                assertEquals("datetime", columnType(c, "job_ingestion_locks", "expires_at"));
                assertEquals("NO", isNullable(c, "job_ingestion_locks", "lock_name"));
                assertEquals("NO", isNullable(c, "job_ingestion_locks", "owner_id"));
                assertEquals("NO", isNullable(c, "job_ingestion_locks", "acquired_at"));
                assertEquals("NO", isNullable(c, "job_ingestion_locks", "expires_at"));
                assertEquals(6, datetimePrecision(c, "job_ingestion_locks", "acquired_at"));
                assertEquals(6, datetimePrecision(c, "job_ingestion_locks", "expires_at"));
                assertEquals("PRI", columnKey(c, "job_ingestion_locks", "lock_name"));

                assertEquals("bigint", columnType(c, "job_ingestion_runs", "id"));
                assertEquals("PRI", columnKey(c, "job_ingestion_runs", "id"));
                assertEquals("varchar", columnType(c, "job_ingestion_runs", "run_id"));
                assertEquals("UNI", columnKey(c, "job_ingestion_runs", "run_id"));
                assertEquals("NO", isNullable(c, "job_ingestion_runs", "run_id"));
                assertEquals("NO", isNullable(c, "job_ingestion_runs", "trigger_type"));
                assertEquals("NO", isNullable(c, "job_ingestion_runs", "status"));
                assertEquals("NO", isNullable(c, "job_ingestion_runs", "started_at"));
                assertEquals("YES", isNullable(c, "job_ingestion_runs", "finished_at"));
                assertEquals("YES", isNullable(c, "job_ingestion_runs", "error_message"));
                assertEquals("YES", isNullable(c, "job_ingestion_runs", "source_stats_json"));
                assertEquals(6, datetimePrecision(c, "job_ingestion_runs", "started_at"));
                assertEquals(6, datetimePrecision(c, "job_ingestion_runs", "finished_at"));
                assertEquals("int", columnType(c, "job_ingestion_runs", "discovered"));
                assertEquals("int", columnType(c, "job_ingestion_runs", "published"));
                assertEquals("int", columnType(c, "job_ingestion_runs", "duplicates"));
                assertEquals("int", columnType(c, "job_ingestion_runs", "rejected"));
                assertEquals("int", columnType(c, "job_ingestion_runs", "expired"));
                assertEquals("0", columnDefault(c, "job_ingestion_runs", "discovered"));
                assertEquals("0", columnDefault(c, "job_ingestion_runs", "published"));
                assertEquals("0", columnDefault(c, "job_ingestion_runs", "duplicates"));
                assertEquals("0", columnDefault(c, "job_ingestion_runs", "rejected"));
                assertEquals("0", columnDefault(c, "job_ingestion_runs", "expired"));

                assertIndex(c, "job_ingestion_runs", "idx_ingestion_run_started", false, "started_at");
                assertIndex(c, "job_ingestion_runs", "idx_ingestion_run_status", false, "status");

                // migration history
                assertEquals(1, queryInt(c, "select count(*) from flyway_schema_history where success = 1"));
                assertEquals("1", queryString(c, "select version from flyway_schema_history where success = 1 order by installed_rank desc limit 1"));

                // idempotency: second migrate is a no-op (history prevents re-run)
                var second = flyway.migrate();
                assertEquals(0, second.migrationsExecuted, "Already-applied migration must not rerun");
            }
        }
    }

    @Test
    void migrationCreatesDedupeIndexWhenJobPostingsTableExists() throws Exception {
        try (MySQLContainer<?> db = mysql("srh_dedupe")) {
            db.start();
            try (Connection c = connect(db)) {
                // Representative existing table (minimal columns needed by index).
                c.createStatement().execute("CREATE TABLE job_postings ("
                        + "id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, "
                        + "dedupe_key VARCHAR(64) NULL, "
                        + "status VARCHAR(24) NOT NULL"
                        + ") ENGINE=InnoDB");
                c.createStatement().execute(
                        "INSERT INTO job_postings (dedupe_key, status) VALUES ('abc', 'PUBLISHED'), (NULL, 'PUBLISHED'), (NULL, 'DRAFT')");
            }

            // Existing-schema adoption: baseline at 0 so V1 executes safely.
            var result = Flyway.configure()
                    .dataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword())
                    .locations("classpath:db/migration/mysql")
                    .baselineOnMigrate(true)
                    .baselineVersion("0")
                    .load()
                    .migrate();
            assertTrue(result.success);
            assertEquals(1, result.migrationsExecuted);

            try (Connection c = connect(db)) {
                assertIndex(c, "job_postings", "uk_job_dedupe", true, "dedupe_key");
                assertEquals(1, queryInt(c,
                        "select count(*) from information_schema.statistics where table_schema = database() and table_name='job_postings' and index_name='uk_job_dedupe' and non_unique=0"));
            }
        }
    }

    @Test
    void migrationFailsLoudlyWhenExistingDedupeKeysConflict() throws Exception {
        try (MySQLContainer<?> db = mysql("srh_dupes")) {
            db.start();
            try (Connection c = connect(db)) {
                c.createStatement().execute("CREATE TABLE job_postings ("
                        + "id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, "
                        + "dedupe_key VARCHAR(64) NULL"
                        + ") ENGINE=InnoDB");
                c.createStatement().execute(
                        "INSERT INTO job_postings (dedupe_key) VALUES ('same-key'), ('same-key')");
            }

            Flyway flyway = Flyway.configure()
                    .dataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword())
                    .locations("classpath:db/migration/mysql")
                    .baselineOnMigrate(true)
                    .baselineVersion("0")
                    .load();
            FlywayException failure = assertThrows(FlywayException.class, flyway::migrate,
                    "Duplicate dedupe_key values must block the unique-index migration");
            assertNotNull(failure.getMessage());

            try (Connection c = connect(db)) {
                // Flyway records failed migration; schema remains in a visible failed state.
                assertEquals(0, queryInt(c,
                        "select count(*) from flyway_schema_history where success = 1 and version = '1'"));
                // existing data untouched
                assertEquals(2, queryInt(c, "select count(*) from job_postings"));
            }
        }
    }

    @Test
    void existingSchemaAdoptionRequiresBaselineAndThenValidates() throws Exception {
        try (MySQLContainer<?> db = mysql("srh_adopt")) {
            db.start();
            // Simulate an existing pre-Flyway database (tables created by ddl-auto=update).
            try (Connection c = connect(db)) {
                c.createStatement().execute("CREATE TABLE job_ingestion_locks ("
                        + "lock_name VARCHAR(64) NOT NULL PRIMARY KEY, "
                        + "owner_id VARCHAR(64) NOT NULL, "
                        + "acquired_at DATETIME(6) NOT NULL, "
                        + "expires_at DATETIME(6) NOT NULL) ENGINE=InnoDB");
                c.createStatement().execute("CREATE TABLE job_ingestion_runs ("
                        + "id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, "
                        + "run_id VARCHAR(64) NOT NULL, "
                        + "trigger_type VARCHAR(20) NOT NULL, "
                        + "status VARCHAR(20) NOT NULL DEFAULT 'RUNNING', "
                        + "started_at DATETIME(6) NOT NULL, "
                        + "finished_at DATETIME(6) NULL, "
                        + "discovered INT NOT NULL DEFAULT 0, "
                        + "published INT NOT NULL DEFAULT 0, "
                        + "duplicates INT NOT NULL DEFAULT 0, "
                        + "rejected INT NOT NULL DEFAULT 0, "
                        + "expired INT NOT NULL DEFAULT 0, "
                        + "error_message TEXT NULL, "
                        + "source_stats_json TEXT NULL, "
                        + "CONSTRAINT uk_ingestion_run_id UNIQUE (run_id)) ENGINE=InnoDB");
                c.createStatement().execute("CREATE INDEX idx_ingestion_run_started ON job_ingestion_runs (started_at)");
                c.createStatement().execute("CREATE INDEX idx_ingestion_run_status ON job_ingestion_runs (status)");
                c.createStatement().execute("CREATE TABLE job_postings ("
                        + "id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, "
                        + "dedupe_key VARCHAR(64) NULL, "
                        + "status VARCHAR(24) NOT NULL) ENGINE=InnoDB");
                c.createStatement().execute("CREATE UNIQUE INDEX uk_job_dedupe ON job_postings (dedupe_key)");
                // Existing production-like row proves no data loss.
                c.createStatement().execute("INSERT INTO job_postings (dedupe_key, status) VALUES ('keep-me', 'PUBLISHED')");
            }

            // Blind migrate on a non-empty, non-baselined DB must fail loudly.
            assertThrows(FlywayException.class, () -> flyway(db).migrate(),
                    "Existing non-empty schema without history must not be silently migrated");

            // Representative adoption: baseline at 0 so V1 executes; V1 is conditional
            // and must be safe on an already-correct existing schema.
            Flyway adopt = Flyway.configure()
                    .dataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword())
                    .locations("classpath:db/migration/mysql")
                    .baselineOnMigrate(true)
                    .baselineVersion("0")
                    .baselineDescription("existing-schema-before-ingestion-migration")
                    .load();
            var migrated = adopt.migrate();
            assertTrue(migrated.success);
            assertEquals(1, migrated.migrationsExecuted, "V1 must execute after baseline-0 adoption");
            // A follow-up migrate is a no-op once V1 is recorded.
            var followUp = adopt.migrate();
            assertEquals(0, followUp.migrationsExecuted);

            try (Connection c = connect(db)) {
                assertEquals("keep-me", queryString(c, "select dedupe_key from job_postings where id = 1"));
                assertEquals(1, queryInt(c,
                        "select count(*) from flyway_schema_history where version = '1' and success = 1"));
                // Structure still correct.
                assertIndex(c, "job_postings", "uk_job_dedupe", true, "dedupe_key");
                assertEquals("PRI", columnKey(c, "job_ingestion_locks", "lock_name"));
            }
        }
    }

    @Test
    void intentionallyInvalidMigrationFailsInIsolatedDatabase() throws Exception {
        try (MySQLContainer<?> db = mysql("srh_bad")) {
            db.start();
            Flyway bad = Flyway.configure()
                    .dataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword())
                    .locations("classpath:db/migration/bad")
                    .load();

            assertThrows(FlywayException.class, bad::migrate,
                    "An invalid migration must fail loudly, never be silently ignored");
        }
    }

    // --------------------------------------------------------------- helpers

    private static MySQLContainer<?> mysql(String name) {
        return new MySQLContainer<>("mysql:8.4")
                .withDatabaseName(name)
                .withUsername("test")
                .withPassword("test");
    }

    private static Flyway flyway(MySQLContainer<?> db) {
        return Flyway.configure()
                .dataSource(db.getJdbcUrl(), db.getUsername(), db.getPassword())
                .locations("classpath:db/migration/mysql")
                .load();
    }

    private static Connection connect(MySQLContainer<?> db) throws SQLException {
        return DriverManager.getConnection(db.getJdbcUrl(), db.getUsername(), db.getPassword());
    }

    private static void assertMysql84(Connection c) throws SQLException {
        String version = queryString(c, "select version()");
        assertNotNull(version);
        assertTrue(version.startsWith("8.4"), "Expected MySQL 8.4, got " + version);
    }

    private static void assertColumns(Connection c, String table, Set<String> expected) throws SQLException {
        Set<String> actual = new LinkedHashSet<>();
        try (ResultSet rs = c.getMetaData().getColumns(null, null, table, null)) {
            while (rs.next()) actual.add(rs.getString("COLUMN_NAME"));
        }
        assertEquals(expected, actual, "Columns for " + table);
    }

    private static String columnType(Connection c, String table, String column) throws SQLException {
        return queryString(c, "select data_type from information_schema.columns where table_schema = database() and table_name='" + table + "' and column_name='" + column + "'");
    }

    private static String isNullable(Connection c, String table, String column) throws SQLException {
        return queryString(c, "select is_nullable from information_schema.columns where table_schema = database() and table_name='" + table + "' and column_name='" + column + "'");
    }

    private static int datetimePrecision(Connection c, String table, String column) throws SQLException {
        return queryInt(c, "select datetime_precision from information_schema.columns where table_schema = database() and table_name='" + table + "' and column_name='" + column + "'");
    }

    private static String columnKey(Connection c, String table, String column) throws SQLException {
        return queryString(c, "select column_key from information_schema.columns where table_schema = database() and table_name='" + table + "' and column_name='" + column + "'");
    }

    private static String columnDefault(Connection c, String table, String column) throws SQLException {
        return queryString(c, "select column_default from information_schema.columns where table_schema = database() and table_name='" + table + "' and column_name='" + column + "'");
    }

    private static void assertIndex(Connection c, String table, String index, boolean unique, String... columns) throws SQLException {
        List<String> actual = new ArrayList<>();
        int nonUnique = -1;
        try (ResultSet rs = c.getMetaData().getIndexInfo(null, null, table, false, false)) {
            while (rs.next()) {
                if (index.equals(rs.getString("INDEX_NAME"))) {
                    actual.add(rs.getString("COLUMN_NAME"));
                    nonUnique = rs.getInt("NON_UNIQUE");
                }
            }
        }
        assertEquals(List.of(columns), actual, "Index columns for " + table + "." + index);
        assertEquals(unique ? 0 : 1, nonUnique, "Uniqueness for " + table + "." + index);
    }

    private static String queryString(Connection c, String sql) throws SQLException {
        try (ResultSet rs = c.createStatement().executeQuery(sql)) {
            assertTrue(rs.next(), "No row for: " + sql);
            return rs.getString(1);
        }
    }

    private static int queryInt(Connection c, String sql) throws SQLException {
        try (ResultSet rs = c.createStatement().executeQuery(sql)) {
            assertTrue(rs.next(), "No row for: " + sql);
            return rs.getInt(1);
        }
    }
}
