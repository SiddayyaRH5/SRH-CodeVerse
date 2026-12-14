package com.srhcodeverse.backend.jobs;

import com.srhcodeverse.backend.jobs.entity.JobIngestionLock;
import com.srhcodeverse.backend.jobs.repository.JobIngestionLockRepository;
import com.srhcodeverse.backend.jobs.service.DatabaseClock;
import com.srhcodeverse.backend.jobs.service.JobIngestionLockService;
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
import java.sql.Statement;
import java.time.Duration;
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

import static org.junit.jupiter.api.Assertions.*;

/**
 * First real MySQL 8.4 verification of the distributed ingestion lock using
 * disposable Testcontainers infrastructure, real InnoDB tables and the real
 * lock service/repository (no mocks).
 */
@SpringBootTest
@Testcontainers
@TestPropertySource(properties = {
        "jwt.secret=mysql-lock-test-secret-key-at-least-32b",
        "spring.security.oauth2.client.registration.google.client-id=test-google",
        "spring.security.oauth2.client.registration.google.client-secret=test-google-secret",
        "spring.security.oauth2.client.registration.github.client-id=test-github",
        "spring.security.oauth2.client.registration.github.client-secret=test-github-secret",
        "otp.enabled=true",
        "otp.hmac-secret=mysql-lock-hmac-secret-at-least-32b",
        "spring.jpa.hibernate.ddl-auto=update",
        "job.ingestion.feed-urls="
})
class JobIngestionLockMySqlIntegrationTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("srh_lock_test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
    }

    @Autowired private JobIngestionLockService lockService;
    @Autowired private JobIngestionLockRepository lockRepository;
    @Autowired private DataSource dataSource;
    @Autowired private DatabaseClock databaseClock;

    @Test
    void concurrentAcquireHasExactlyOneWinnerOnMySql() throws Exception {
        lockRepository.deleteAll();
        String lockName = "mysql-test-" + UUID.randomUUID();
        CyclicBarrier barrier = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        Callable<Optional<String>> contender = () -> {
            barrier.await(15, TimeUnit.SECONDS);
            return lockService.acquire(lockName);
        };

        Future<Optional<String>> first = executor.submit(contender);
        Future<Optional<String>> second = executor.submit(contender);
        List<String> results = new ArrayList<>();
        List<String> winners = new ArrayList<>();
        try {
            for (Future<Optional<String>> future : List.of(first, second)) {
                Optional<String> value = future.get(30, TimeUnit.SECONDS);
                results.add(value.map(owner -> "ACQUIRED:" + owner).orElse("NOT_ACQUIRED"));
                value.ifPresent(winners::add);
            }
        } finally {
            executor.shutdownNow();
        }

        JobIngestionLock persisted = lockRepository.findById(lockName).orElseThrow();
        String diagnostics = "threadResults=" + results + " successfulOwners=" + winners
                + " persistedOwner=" + persisted.getOwnerId()
                + " acquiredAt=" + persisted.getAcquiredAt()
                + " expiresAt=" + persisted.getExpiresAt()
                + " dbNow=" + databaseClock.now();

        assertEquals(1, winners.size(), "Exactly one caller may win. " + diagnostics);
        assertEquals(persisted.getOwnerId(), winners.get(0), "Persisted owner must be the winner. " + diagnostics);
        assertEquals(Duration.ofMinutes(15),
                Duration.between(persisted.getAcquiredAt(), persisted.getExpiresAt()),
                "The default lease must stay 15 minutes. " + diagnostics);
        assertTrue(persisted.getExpiresAt().isAfter(databaseClock.now()),
                "Lease must be in the future according to the database clock. " + diagnostics);
    }

    @Test
    void containerIsRealMySqlWithInnoDbAndUniqueLockName() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            assertEquals("MySQL", connection.getMetaData().getDatabaseProductName());
            String version = connection.getMetaData().getDatabaseProductVersion();
            try (Statement statement = connection.createStatement()) {
                try (ResultSet engine = statement.executeQuery(
                        "select ENGINE from information_schema.TABLES "
                                + "where TABLE_SCHEMA = database() and TABLE_NAME = 'job_ingestion_locks'")) {
                    assertTrue(engine.next(), "job_ingestion_locks table must exist");
                    assertEquals("InnoDB", engine.getString(1));
                }
                try (ResultSet primaryKey = statement.executeQuery(
                        "select COLUMN_NAME from information_schema.KEY_COLUMN_USAGE "
                                + "where TABLE_SCHEMA = database() and TABLE_NAME = 'job_ingestion_locks' "
                                + "and CONSTRAINT_NAME = 'PRIMARY'")) {
                    assertTrue(primaryKey.next());
                    assertEquals("lock_name", primaryKey.getString(1));
                }
                try (ResultSet isolation = statement.executeQuery("select @@transaction_isolation")) {
                    assertTrue(isolation.next());
                    System.out.println("MySQL version=" + version + " isolation=" + isolation.getString(1));
                }
            }
        }
    }
}
