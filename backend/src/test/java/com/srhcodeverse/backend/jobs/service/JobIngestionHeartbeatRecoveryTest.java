package com.srhcodeverse.backend.jobs.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Phase 6C-18 deterministic heartbeat failure/recovery tests. The lock service is
 * mocked so each renewal outcome is controlled exactly; lease semantics themselves
 * are covered by the real-database lock tests.
 */
class JobIngestionHeartbeatRecoveryTest {

    private static final String LOCK = JobIngestionLockService.INGESTION_LOCK;

    private JobIngestionLockService lockService;
    private IngestionLeaseHeartbeat heartbeat;

    @BeforeEach
    void setUp() {
        lockService = mock(JobIngestionLockService.class);
        // lease PT2S, heartbeat PT100ms, retry PT20ms (constructor invariants hold).
        heartbeat = new IngestionLeaseHeartbeat(lockService, mock(DatabaseClock.class),
                Duration.ofSeconds(2), Duration.ofMillis(100), Duration.ofMillis(20));
    }

    @AfterEach
    void tearDown() {
        heartbeat.shutdown();
    }

    /** One failed renewal is retried and the heartbeat recovers without losing ownership. */
    @Test
    void oneFailedRenewalIsRetriedAndRecovers() {
        AtomicInteger attempts = new AtomicInteger();
        when(lockService.renew(anyString(), anyString()))
                .thenAnswer(invocation -> attempts.incrementAndGet() >= 2);

        heartbeat.start("owner-1");

        await("heartbeat to renew at least three times", () -> attempts.get() >= 3);
        assertFalse(heartbeat.isOwnershipLost(), "A single failed renewal must not lose ownership");
        assertEquals("", heartbeat.failureReason());
    }

    /** Two consecutive failed renewals lose ownership and stop the heartbeat loop. */
    @Test
    void twoConsecutiveFailedRenewalsLoseOwnershipAndStopRenewing() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        when(lockService.renew(anyString(), anyString()))
                .thenAnswer(invocation -> {
                    attempts.incrementAndGet();
                    return false;
                });

        heartbeat.start("owner-2");

        await("ownership loss", heartbeat::isOwnershipLost);
        assertEquals(2, attempts.get(), "Exactly one renewal plus one retry may run");
        Thread.sleep(300L);
        assertEquals(2, attempts.get(), "A lost heartbeat must not keep renewing");
        assertTrue(heartbeat.failureReason().contains("after retry"),
                "Failure reason must mention the retry: " + heartbeat.failureReason());
    }

    /** A database connectivity failure during renewal is treated as a failed renewal. */
    @Test
    void connectivityFailureDuringRenewalLosesOwnership() {
        AtomicInteger attempts = new AtomicInteger();
        when(lockService.renew(anyString(), anyString()))
                .thenAnswer(invocation -> {
                    attempts.incrementAndGet();
                    throw new DataAccessResourceFailureException("connection refused");
                });

        heartbeat.start("owner-3");

        await("ownership loss after connectivity failure", heartbeat::isOwnershipLost);
        assertEquals(2, attempts.get(), "The retry must also be attempted");
        assertTrue(heartbeat.failureReason().contains("connection refused"),
                "The database error must be preserved: " + heartbeat.failureReason());
    }

    /** assertOwner() must stop further processing once ownership is lost. */
    @Test
    void assertOwnerStopsProcessingAfterOwnershipLoss() {
        when(lockService.renew(anyString(), anyString())).thenReturn(false);
        heartbeat.start("owner-4");
        await("ownership loss", heartbeat::isOwnershipLost);

        IngestionLeaseHeartbeat.OwnershipLostException failure = assertThrows(
                IngestionLeaseHeartbeat.OwnershipLostException.class, heartbeat::assertOwner);
        assertFalse(failure.getMessage().isBlank(), "The ownership-loss reason must be reported");
    }

    /** assertOwner() does not throw while ownership is still held. */
    @Test
    void assertOwnerPassesWhileOwnershipIsHeld() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        when(lockService.renew(anyString(), anyString())).thenAnswer(invocation -> {
            attempts.incrementAndGet();
            return true;
        });
        heartbeat.start("owner-5");
        await("a successful renewal", () -> attempts.get() >= 1);

        assertDoesNotThrow(heartbeat::assertOwner);
        assertFalse(heartbeat.isOwnershipLost());
    }

    /** close() is a hard barrier: it waits for an in-flight renewal to finish. */
    @Test
    void closeWaitsForAnInFlightRenewal() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean renewalFinished = new AtomicBoolean(false);
        when(lockService.renew(anyString(), anyString())).thenAnswer(invocation -> {
            entered.countDown();
            // close() cancels the scheduled future with interruption; the barrier must
            // still wait for the renewal monitor, so we keep blocking until released.
            boolean done = false;
            while (!done) {
                try {
                    done = release.await(10, TimeUnit.SECONDS);
                } catch (InterruptedException ignored) {
                    // keep waiting - this proves close() waits on the monitor
                }
            }
            renewalFinished.set(true);
            return true;
        });

        heartbeat.start("owner-6");
        assertTrue(entered.await(10, TimeUnit.SECONDS), "Renewal never started");
        Thread closer = new Thread(heartbeat::close, "heartbeat-closer");
        closer.start();

        Thread.sleep(300L);
        assertTrue(closer.isAlive(), "close() must block until the in-flight renewal completes");
        assertFalse(renewalFinished.get(), "The renewal must still be in flight");

        release.countDown();
        closer.join(10_000L);
        assertFalse(closer.isAlive(), "close() must return after the renewal finished");
        assertTrue(renewalFinished.get());
    }

    /** Once closed, no further renewal may run (a late heartbeat cannot act after release). */
    @Test
    void closedHeartbeatNeverRenewsAgain() throws Exception {
        AtomicInteger attempts = new AtomicInteger();
        when(lockService.renew(anyString(), anyString()))
                .thenAnswer(invocation -> {
                    attempts.incrementAndGet();
                    return true;
                });

        heartbeat.start("owner-7");
        await("initial renewal", () -> attempts.get() >= 1);
        heartbeat.close();
        int afterClose = attempts.get();

        Thread.sleep(400L);
        assertEquals(afterClose, attempts.get(), "No renewal may run after close()");
    }

    /**
     * The dedicated executor thread terminates cleanly on shutdown.
     *
     * <p>This verifies the exact executor created by this test instance (not global
     * JVM thread names, which other Spring contexts may also use under full-suite
     * load). {@code shutdown()} must stop scheduling, shut the executor down, and
     * leave no worker thread alive.</p>
     */
    @Test
    void heartbeatExecutorTerminatesCleanly() throws Exception {
        when(lockService.renew(anyString(), anyString())).thenReturn(true);
        ScheduledExecutorService executor = executorOf(heartbeat);

        AtomicReference<Thread> worker = new AtomicReference<>();
        // Pin the worker thread identity for this exact single-thread executor.
        executor.submit(() -> worker.set(Thread.currentThread())).get(5, TimeUnit.SECONDS);
        assertNotNull(worker.get(), "heartbeat executor worker must exist");

        heartbeat.start("owner-8");
        await("a successful renewal", () -> !heartbeat.isOwnershipLost() && worker.get().isAlive());

        heartbeat.close();
        heartbeat.shutdown();

        assertTrue(executor.isShutdown(), "executor must be shut down");
        assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS),
                "heartbeat executor must terminate after shutdown");
        assertTrue(executor.isTerminated(), "heartbeat executor must report terminated");
        assertFalse(worker.get().isAlive(),
                "the heartbeat worker thread for this executor must not remain alive");
    }

    /** close() is idempotent and safe when the heartbeat never started. */
    @Test
    void closeIsIdempotent() {
        assertDoesNotThrow(heartbeat::close);
        assertDoesNotThrow(heartbeat::close);
        heartbeat.start("owner-9");
        assertDoesNotThrow(heartbeat::close);
        assertDoesNotThrow(heartbeat::close);
    }

    // --------------------------------------------------------------- helpers

    private static ScheduledExecutorService executorOf(IngestionLeaseHeartbeat target) throws Exception {
        Field field = IngestionLeaseHeartbeat.class.getDeclaredField("executor");
        field.setAccessible(true);
        return (ScheduledExecutorService) field.get(target);
    }

    private static void await(String description, BooleanSupplier condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) return;
            try {
                Thread.sleep(20L);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new AssertionError("interrupted while waiting for " + description, ex);
            }
        }
        throw new AssertionError("Timed out waiting for " + description);
    }
}
