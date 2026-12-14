package com.srhcodeverse.backend.jobs;

import com.srhcodeverse.backend.jobs.entity.JobIngestionLock;
import com.srhcodeverse.backend.jobs.repository.JobIngestionLockRepository;
import com.srhcodeverse.backend.jobs.service.DatabaseClock;
import com.srhcodeverse.backend.jobs.service.JobIngestionLockService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Real MySQL 8.4 verification of the distributed ingestion lock against a
 * disposable, externally managed container (Docker CLI), for environments where
 * Testcontainers cannot discover the Docker daemon.
 *
 * <p>Only runs when the explicit test-only system properties are supplied:
 * {@code test.mysql.url}, {@code test.mysql.username}, {@code test.mysql.password}.
 * The URL is additionally restricted to the disposable local instance on
 * 127.0.0.1:3307 and the dedicated schema {@code srh_lock_test} so this test can
 * never point at production.</p>
 *
 * <p>Schema initialization: the application context (including DataSeeder) needs
 * the full mapping set, so Hibernate {@code ddl-auto=update} is used. It is scoped
 * to the throwaway {@code srh_lock_test} database in the disposable container and
 * is the same mapping-driven strategy the existing integration tests use; no
 * production database is ever contacted.</p>
 *
 * <p>This class exercises the real {@link JobIngestionLockService} and
 * {@link JobIngestionLockRepository}; there are no mocks and no H2 substitution.</p>
 */
@SpringBootTest
@EnabledIfSystemProperty(named = "test.mysql.url", matches = ".+")
@TestPropertySource(properties = {
        "jwt.secret=mysql-external-lock-test-secret-key-at-least-32b",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=mysql-external-lock-hmac-secret-at-least-32b",
        "job.ingestion.feed-urls="
})
class JobIngestionLockExternalMySqlIntegrationTest {

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        String url = required("test.mysql.url");
        if (!url.startsWith("jdbc:mysql://127.0.0.1:3307/")) {
            throw new IllegalStateException(
                    "Refusing to run: test.mysql.url must target the disposable local MySQL on "
                            + "127.0.0.1:3307, but was " + url);
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> required("test.mysql.username"));
        registry.add("spring.datasource.password", () -> required("test.mysql.password"));
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
    }

    private static String required(String key) {
        String value = System.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required system property -D" + key);
        }
        return value;
    }

    @Autowired private JobIngestionLockService lockService;
    @Autowired private JobIngestionLockRepository lockRepository;
    @Autowired private DataSource dataSource;
    @Autowired private DatabaseClock databaseClock;

    private record ContenderOutcome(String thread, Optional<String> owner) {
    }

    /** Test A: the connection really is MySQL 8.4/InnoDB with the expected lock schema. */
    @Test
    void reportsRealMySqlIdentityAndLockSchema() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            String product = connection.getMetaData().getDatabaseProductName();
            String version = connection.getMetaData().getDatabaseProductVersion();
            String url = connection.getMetaData().getURL();
            String engine;
            String lockNameColumn;
            String isolation;

            try (Statement statement = connection.createStatement()) {
                try (ResultSet result = statement.executeQuery(
                        "select ENGINE from information_schema.TABLES "
                                + "where TABLE_SCHEMA = database() and TABLE_NAME = 'job_ingestion_locks'")) {
                    assertTrue(result.next(), "job_ingestion_locks table must exist");
                    engine = result.getString(1);
                }
                try (ResultSet result = statement.executeQuery(
                        "select COLUMN_NAME from information_schema.KEY_COLUMN_USAGE "
                                + "where TABLE_SCHEMA = database() and TABLE_NAME = 'job_ingestion_locks' "
                                + "and CONSTRAINT_NAME = 'PRIMARY' order by ORDINAL_POSITION")) {
                    assertTrue(result.next(), "Lock table must have a primary key");
                    lockNameColumn = result.getString(1);
                }
                try (ResultSet result = statement.executeQuery("select @@transaction_isolation")) {
                    assertTrue(result.next());
                    isolation = result.getString(1);
                }
            }

            assertEquals("MySQL", product);
            assertTrue(url.contains("127.0.0.1:3307"),
                    "Test must run against the disposable local MySQL, not production: " + url);
            assertTrue(url.contains("/srh_lock_test"),
                    "Test must run against the dedicated disposable schema: " + url);
            assertEquals("InnoDB", engine);
            assertEquals("lock_name", lockNameColumn);

            System.out.println("[MYSQL-LOCK] identity product=" + product
                    + " version=" + version
                    + " url=" + url
                    + " engine=" + engine
                    + " primaryKey=" + lockNameColumn
                    + " isolation=" + isolation);
        }
    }

    /** Test B: two independent callers race for an absent lock; exactly one may win. */
    @Test
    void concurrentAcquireHasExactlyOneWinnerOnMySql() throws Exception {
        String lockName = "external-mysql-lock-" + UUID.randomUUID();
        assertFalse(lockRepository.existsById(lockName),
                "Lock row must be absent before the race: " + lockName);

        CyclicBarrier barrier = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Callable<ContenderOutcome> contender = () -> {
            String thread = Thread.currentThread().getName();
            // No arbitrary sleep: both contenders start together, then run the real service.
            barrier.await(15, TimeUnit.SECONDS);
            return new ContenderOutcome(thread, lockService.acquire(lockName));
        };

        List<ContenderOutcome> outcomes = new ArrayList<>();
        try {
            Future<ContenderOutcome> first = executor.submit(contender);
            Future<ContenderOutcome> second = executor.submit(contender);
            outcomes.add(first.get(30, TimeUnit.SECONDS));
            outcomes.add(second.get(30, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }

        List<String> successfulOwners = outcomes.stream()
                .flatMap(outcome -> outcome.owner().stream())
                .toList();

        // Read the result on a fresh connection so only committed state is observed.
        String persistedOwner;
        LocalDateTime persistedAcquiredAt;
        LocalDateTime persistedExpiresAt;
        LocalDateTime rawDbNow;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "select owner_id, acquired_at, expires_at from job_ingestion_locks where lock_name = ?")) {
            statement.setString(1, lockName);
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next(),
                        "The winning acquisition must be committed and visible on a fresh connection: " + lockName);
                persistedOwner = result.getString("owner_id");
                persistedAcquiredAt = result.getObject("acquired_at", LocalDateTime.class);
                persistedExpiresAt = result.getObject("expires_at", LocalDateTime.class);
            }
            try (Statement clockStatement = connection.createStatement();
                 ResultSet clock = clockStatement.executeQuery("select localtimestamp(6)")) {
                clock.next();
                rawDbNow = clock.getObject(1, LocalDateTime.class);
            }
        }

        String diagnostics = "[MYSQL-LOCK] lock=" + lockName
                + " outcomes=" + outcomes.stream()
                        .map(outcome -> outcome.thread() + "="
                                + outcome.owner().map(owner -> "ACQUIRED:" + owner).orElse("NOT_ACQUIRED"))
                        .toList()
                + " successfulOwners=" + successfulOwners
                + " persistedOwner=" + persistedOwner
                + " persistedAcquiredAt=" + persistedAcquiredAt
                + " persistedExpiresAt=" + persistedExpiresAt
                + " rawDbNow=" + rawDbNow
                + " clockNow=" + databaseClock.now();
        System.out.println(diagnostics);

        assertEquals(2, outcomes.size(), "Both contenders must report a result. " + diagnostics);
        assertEquals(1, successfulOwners.size(), "Exactly one caller may win. " + diagnostics);
        assertEquals(persistedOwner, successfulOwners.get(0),
                "Persisted owner must be the single winner. " + diagnostics);
        assertEquals(Duration.ofMinutes(15),
                Duration.between(persistedAcquiredAt, persistedExpiresAt),
                "The default lease must stay 15 minutes. " + diagnostics);
        assertTrue(persistedExpiresAt.isAfter(rawDbNow),
                "Persisted lease must be in the future according to the raw database time. " + diagnostics);
        assertTrue(persistedExpiresAt.isAfter(persistedAcquiredAt),
                "Persisted lease must expire after it was acquired. " + diagnostics);
    }

    /** Regression guard: repeated absent-row races on real MySQL keep exactly one winner. */
    @Test
    void repeatedConcurrentAcquireKeepsOneWinnerOnMySql() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            for (int race = 0; race < 10; race++) {
                String lockName = "mysql-race-" + UUID.randomUUID();
                CyclicBarrier barrier = new CyclicBarrier(2);
                Callable<Optional<String>> contender = () -> {
                    barrier.await(15, TimeUnit.SECONDS);
                    return lockService.acquire(lockName);
                };
                Future<Optional<String>> first = executor.submit(contender);
                Future<Optional<String>> second = executor.submit(contender);
                int winners = (first.get(30, TimeUnit.SECONDS).isPresent() ? 1 : 0)
                        + (second.get(30, TimeUnit.SECONDS).isPresent() ? 1 : 0);
                assertEquals(1, winners, "Race " + race + " must have exactly one winner");
                lockRepository.deleteById(lockName);
            }
        } finally {
            executor.shutdownNow();
        }
    }

    /** L2: the clock reads the real MySQL timestamp with sub-second precision. */
    @Test
    void databaseClockMatchesDatabaseTime() throws Exception {
        LocalDateTime fromClock = databaseClock.now();
        Instant fromJdbc;
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("select localtimestamp(6)")) {
            result.next();
            fromJdbc = result.getTimestamp(1).toInstant();
        }

        assertNotNull(fromClock);
        assertNotNull(fromJdbc);
        Instant clockInstant = fromClock.atZone(ZoneId.systemDefault()).toInstant();
        assertTrue(Duration.between(clockInstant, fromJdbc).abs().compareTo(Duration.ofSeconds(5)) <= 0,
                "Clock must come from MySQL: clock=" + clockInstant + " jdbc=" + fromJdbc);

        boolean sawSubSecond = false;
        for (int i = 0; i < 5; i++) {
            if (databaseClock.now().getNano() != 0) {
                sawSubSecond = true;
                break;
            }
        }
        assertTrue(sawSubSecond, "MySQL clock must preserve sub-second precision");
    }

    /** L2: acquisition expiry is database time plus the default 15-minute lease. */
    @Test
    void acquisitionUsesDatabaseTimeAndDefaultLease() {
        String lockName = "mysql-lease-" + UUID.randomUUID();
        String owner = lockService.acquire(lockName).orElseThrow();

        JobIngestionLock lock = lockRepository.findById(lockName).orElseThrow();
        assertEquals(Duration.ofMinutes(15),
                Duration.between(lock.getAcquiredAt(), lock.getExpiresAt()));
        assertTrue(Duration.between(lock.getAcquiredAt(), databaseClock.now()).abs()
                        .compareTo(Duration.ofSeconds(5)) <= 0,
                "acquiredAt must come from the database clock");
        lockService.release(lockName, owner);
    }

    /** L2: correct-owner renewal is based on the database clock. */
    @Test
    void correctOwnerRenewalUsesDatabaseTime() {
        String lockName = "mysql-renew-" + UUID.randomUUID();
        String owner = lockService.acquire(lockName).orElseThrow();
        JobIngestionLock before = lockRepository.findById(lockName).orElseThrow();
        LocalDateTime beforeRenew = databaseClock.now();

        assertTrue(lockService.renew(lockName, owner));

        LocalDateTime afterRenew = databaseClock.now();
        JobIngestionLock after = lockRepository.findById(lockName).orElseThrow();
        assertTrue(after.getExpiresAt().isAfter(before.getExpiresAt()));
        assertEquals(owner, after.getOwnerId());
        assertFalse(after.getExpiresAt().isBefore(beforeRenew.plus(Duration.ofMinutes(15))));
        assertFalse(after.getExpiresAt().isAfter(afterRenew.plus(Duration.ofMinutes(15))));
        lockService.release(lockName, owner);
    }

    /** Defect 1 (MySQL): a wrong owner can never renew a valid lease. */
    @Test
    void wrongOwnerCannotRenewOnMySql() {
        String lockName = "mysql-wrong-owner-renew-" + UUID.randomUUID();
        String owner = lockService.acquire(lockName).orElseThrow();
        JobIngestionLock before = lockRepository.findById(lockName).orElseThrow();
        try {
            assertFalse(lockService.renew(lockName, "not-the-owner"));
            JobIngestionLock after = lockRepository.findById(lockName).orElseThrow();
            assertEquals(owner, after.getOwnerId());
            assertEquals(before.getExpiresAt(), after.getExpiresAt());
        } finally {
            lockService.release(lockName, owner);
        }
    }

    /** Defect 1 (MySQL): an expired lease cannot be renewed. */
    @Test
    void expiredLeaseCannotRenewOnMySql() {
        String lockName = "mysql-expired-renew-" + UUID.randomUUID();
        String owner = lockService.acquire(lockName).orElseThrow();
        expire(lockName);
        JobIngestionLock expired = lockRepository.findById(lockName).orElseThrow();

        assertFalse(lockService.renew(lockName, owner),
                "An expired lease must not be renewable on MySQL");

        JobIngestionLock after = lockRepository.findById(lockName).orElseThrow();
        assertEquals(expired.getExpiresAt(), after.getExpiresAt());
        lockRepository.deleteById(lockName);
    }

    /** Defect 1 (MySQL): a released lease must not be resurrected. */
    @Test
    void releasedLeaseCannotRenewOnMySql() {
        String lockName = "mysql-released-renew-" + UUID.randomUUID();
        String owner = lockService.acquire(lockName).orElseThrow();
        lockService.release(lockName, owner);
        JobIngestionLock released = lockRepository.findById(lockName).orElseThrow();

        assertFalse(lockService.renew(lockName, owner),
                "A released lease must not be renewable on MySQL");

        JobIngestionLock after = lockRepository.findById(lockName).orElseThrow();
        assertEquals(released.getExpiresAt(), after.getExpiresAt());
        lockRepository.deleteById(lockName);
    }

    /** Defect 1 (MySQL): the new owner can renew normally after takeover. */
    @Test
    void newOwnerCanRenewAfterTakeoverOnMySql() {
        String lockName = "mysql-takeover-renew-" + UUID.randomUUID();
        String first = lockService.acquire(lockName).orElseThrow();
        expire(lockName);
        String second = lockService.acquire(lockName).orElseThrow();
        JobIngestionLock before = lockRepository.findById(lockName).orElseThrow();

        assertTrue(lockService.renew(lockName, second));

        JobIngestionLock after = lockRepository.findById(lockName).orElseThrow();
        assertEquals(second, after.getOwnerId());
        assertTrue(after.getExpiresAt().isAfter(before.getExpiresAt()));
        assertNotEquals(first, second);
        lockService.release(lockName, second);
    }

    /** L2: a stale owner cannot renew or move the new owner's lease. */
    @Test
    void staleOwnerRenewalFailsAfterTakeover() {
        String lockName = "mysql-stale-renew-" + UUID.randomUUID();
        String first = lockService.acquire(lockName).orElseThrow();
        expire(lockName);
        String second = lockService.acquire(lockName).orElseThrow();
        JobIngestionLock before = lockRepository.findById(lockName).orElseThrow();

        assertFalse(lockService.renew(lockName, first));

        JobIngestionLock after = lockRepository.findById(lockName).orElseThrow();
        assertEquals(second, after.getOwnerId());
        assertEquals(before.getExpiresAt(), after.getExpiresAt());
        lockService.release(lockName, second);
    }

    /** L2: a stale release after takeover is a no-op and cannot free the new lease. */
    @Test
    void staleOwnerReleaseAfterTakeoverDoesNotAffectNewOwner() {
        String lockName = "mysql-stale-release-" + UUID.randomUUID();
        String first = lockService.acquire(lockName).orElseThrow();
        expire(lockName);
        String second = lockService.acquire(lockName).orElseThrow();
        JobIngestionLock before = lockRepository.findById(lockName).orElseThrow();

        lockService.release(lockName, first);

        JobIngestionLock after = lockRepository.findById(lockName).orElseThrow();
        assertEquals(second, after.getOwnerId());
        assertEquals(before.getExpiresAt(), after.getExpiresAt());
        assertTrue(lockService.acquire(lockName).isEmpty(), "New owner's lease must still block others");

        lockService.release(lockName, second);
        Optional<String> reacquired = lockService.acquire(lockName);
        assertTrue(reacquired.isPresent());
        lockService.release(lockName, reacquired.get());
    }

    /** L2: expired-lease takeover uses database time and the configured lease. */
    @Test
    void expiredLeaseTakeoverUsesDatabaseTime() {
        String lockName = "mysql-expired-" + UUID.randomUUID();
        String first = lockService.acquire(lockName).orElseThrow();
        expire(lockName);
        LocalDateTime beforeTakeover = databaseClock.now();

        String second = lockService.acquire(lockName).orElseThrow();

        JobIngestionLock taken = lockRepository.findById(lockName).orElseThrow();
        assertEquals(second, taken.getOwnerId());
        assertNotEquals(first, taken.getOwnerId());
        assertFalse(taken.getAcquiredAt().isBefore(beforeTakeover.minusSeconds(5)),
                "Takeover must use the database clock");
        assertEquals(Duration.ofMinutes(15),
                Duration.between(taken.getAcquiredAt(), taken.getExpiresAt()));
        lockService.release(lockName, second);
    }

    private void expire(String lockName) {
        JobIngestionLock lock = lockRepository.findById(lockName).orElseThrow();
        lock.setExpiresAt(databaseClock.now().minusMinutes(1));
        lockRepository.save(lock);
    }
}
