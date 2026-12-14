package com.srhcodeverse.backend.jobs.service;

import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;

/**
 * Fail-closed guard: automated ingestion requires the job_postings.dedupe_key
 * unique index. This is verified from database metadata (not assumed from
 * Hibernate ddl-auto) so a fresh/partial schema cannot run unsafe ingestion.
 */
@Component
public class JobIngestionSchemaGuard {

    static final String DEDUPE_INDEX_MESSAGE =
            "Job ingestion blocked: job_postings.dedupe_key unique index is missing. "
                    + "Apply/verify Flyway ingestion migration and schema adoption before enabling ingestion.";

    private final DataSource dataSource;

    public JobIngestionSchemaGuard(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void assertDedupeKeyUniqueIndexPresent() {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            String catalog = connection.getCatalog();
            String schema = connection.getSchema();
            if (hasUniqueDedupeIndex(meta, catalog, schema)) {
                return;
            }
            // Some drivers expect null catalog/schema; try a permissive lookup.
            if (hasUniqueDedupeIndex(meta, null, null)) {
                return;
            }
            throw new IllegalStateException(DEDUPE_INDEX_MESSAGE);
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (SQLException ex) {
            throw new IllegalStateException("Job ingestion blocked: could not verify job_postings.dedupe_key unique index: "
                    + ex.getMessage(), ex);
        }
    }

    private boolean hasUniqueDedupeIndex(DatabaseMetaData meta, String catalog, String schema) throws SQLException {
        // Try exact table name cases used by MySQL/H2.
        for (String table : new String[] {"job_postings", "JOB_POSTINGS"}) {
            try (ResultSet rs = meta.getIndexInfo(catalog, schema, table, false, false)) {
                boolean found = scan(rs);
                if (found) {
                    return true;
                }
            } catch (SQLException ignored) {
                // try next variant
            }
        }
        return false;
    }

    private boolean scan(ResultSet rs) throws SQLException {
        // Group by index name; a single-column unique index on dedupe_key is sufficient.
        java.util.Map<String, IndexInfo> indexes = new java.util.LinkedHashMap<>();
        while (rs.next()) {
            String indexName = rs.getString("INDEX_NAME");
            if (indexName == null) {
                continue;
            }
            String column = rs.getString("COLUMN_NAME");
            boolean nonUnique = rs.getBoolean("NON_UNIQUE");
            short position = rs.getShort("ORDINAL_POSITION");
            IndexInfo info = indexes.computeIfAbsent(indexName, k -> new IndexInfo(!nonUnique));
            info.unique = info.unique && !nonUnique;
            if (position == 1 && column != null) {
                info.firstColumn = column.toLowerCase(Locale.ROOT);
            }
            if (column != null && "dedupe_key".equalsIgnoreCase(column)) {
                info.containsDedupeKey = true;
                info.dedupePosition = position;
            }
        }
        for (IndexInfo info : indexes.values()) {
            if (info.unique && info.containsDedupeKey && info.dedupePosition == 1 && "dedupe_key".equals(info.firstColumn)) {
                return true;
            }
        }
        return false;
    }

    private static final class IndexInfo {
        boolean unique;
        boolean containsDedupeKey;
        short dedupePosition;
        String firstColumn = "";

        private IndexInfo(boolean unique) {
            this.unique = unique;
        }
    }
}
