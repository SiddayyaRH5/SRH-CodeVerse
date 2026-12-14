-- Intentionally invalid migration used by JobIngestionSchemaMigrationMySqlIntegrationTest.
-- It must fail loudly so Flyway cannot silently ignore a broken migration.
CREATE TABLE this_is_not_valid_sql (;
