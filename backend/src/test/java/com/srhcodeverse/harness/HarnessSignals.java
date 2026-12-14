package com.srhcodeverse.harness;

import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Database barrier used to coordinate independent OS processes.
 *
 * <p>Every process writes its state here (ready, acquired, observed owner, phase)
 * and waits here for the parent controller's gates. Because the barrier lives in
 * the same MySQL instance as the distributed lock, an "acquired" signal and the
 * lock row observation are made against the same database the lock uses.</p>
 *
 * <p>Not a stereotype bean: imported explicitly by {@link HarnessApplication} so
 * the main application component scan never discovers it.</p>
 */
public class HarnessSignals {

    private final JdbcTemplate jdbc;

    public HarnessSignals(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    public void put(String key, String value) {
        jdbc.update("insert into harness_signals (signal_key, signal_value, updated_at) "
                        + "values (?, ?, localtimestamp(6)) "
                        + "on duplicate key update signal_value = values(signal_value), "
                        + "updated_at = localtimestamp(6)",
                key, value);
    }

    public String get(String key) {
        List<String> values = jdbc.queryForList(
                "select signal_value from harness_signals where signal_key = ?", String.class, key);
        return values.isEmpty() ? null : values.get(0);
    }

    public int getInt(String key, int fallback) {
        String value = get(key);
        if (value == null) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public String queryString(String sql, Object... args) {
        List<String> values = jdbc.queryForList(sql, String.class, args);
        return values.isEmpty() ? null : values.get(0);
    }

    public int queryInt(String sql, Object... args) {
        Integer value = jdbc.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }

    public LocalDateTime queryTimestamp(String sql, Object... args) {
        Timestamp value = jdbc.queryForObject(sql, Timestamp.class, args);
        return value == null ? null : value.toLocalDateTime();
    }

    public boolean awaitIntAtLeast(String key, int expected, long timeoutMillis)
            throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        while (System.nanoTime() < deadline) {
            if (getInt(key, Integer.MIN_VALUE) >= expected) return true;
            Thread.sleep(20L);
        }
        return getInt(key, Integer.MIN_VALUE) >= expected;
    }

    public boolean awaitValue(String key, String expected, long timeoutMillis)
            throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        while (System.nanoTime() < deadline) {
            if (expected.equals(get(key))) return true;
            Thread.sleep(20L);
        }
        return expected.equals(get(key));
    }

    public boolean awaitPresent(String key, long timeoutMillis) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        while (System.nanoTime() < deadline) {
            if (get(key) != null) return true;
            Thread.sleep(20L);
        }
        return get(key) != null;
    }
}
