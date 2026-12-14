package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.jobs.service.JobIngestionLockService;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Heartbeat that continuously renews the distributed ingestion lock lease while a
 * worker processes sources. If renewal fails or ownership changes, the worker
 * must stop processing.
 *
 * <p>Lifecycle:</p>
 * <ul>
 *   <li>starts after successful lock acquisition (caller responsibility);</li>
 *   <li>runs on a dedicated single-thread daemon executor, independent of the
 *       ingestion thread, so provider HTTP calls cannot block renewal;</li>
 *   <li>renews using {@link JobIngestionLockService#renew(String, String)};</li>
 *   <li>on a failed renewal retries once after {@code heartbeat-retry-delay}; a
 *       second failure marks ownership as lost and stops scheduling;</li>
 *   <li>{@link #close()} is idempotent and waits for an in-flight renewal before
 *       returning, so a late renewal can never resurrect a released lease.</li>
 * </ul>
 *
 * <p>Each renewal is its own short transaction and therefore does not overlap a
 * protected write transaction for longer than the write itself.</p>
 */
@Component
public class IngestionLeaseHeartbeat {

    private static final Logger log = LoggerFactory.getLogger(IngestionLeaseHeartbeat.class);
    private static final String HEARTBEAT_THREAD_NAME = "job-ingestion-lease-heartbeat";

    private final JobIngestionLockService lockService;
    private final Duration heartbeat;
    private final Duration retryDelay;
    private final ScheduledExecutorService executor;

    private final AtomicReference<String> owner = new AtomicReference<>();
    private final AtomicBoolean ownershipLost = new AtomicBoolean(false);
    private final AtomicReference<String> failureReason = new AtomicReference<>("");
    private final AtomicReference<String> lastRenewalError = new AtomicReference<>("");

    /** Guards a renewal against a concurrent close/release. */
    private final Object renewalMonitor = new Object();

    private volatile ScheduledFuture<?> heartbeatFuture;
    private volatile boolean running;

    /**
     * @param lockService      the lock service for acquire/renew/release
     * @param databaseClock    database time source (kept for the lock subsystem wire-up)
     * @param lease            the lease duration (PT15M default)
     * @param heartbeat        interval between renewal attempts (PT5M default)
     * @param retryDelay       delay between first and second renewal attempt (PT10S default)
     */
    @Autowired
    public IngestionLeaseHeartbeat(
            JobIngestionLockService lockService,
            DatabaseClock databaseClock,
            @Value("${job.ingestion.lock.lease:PT15M}") Duration lease,
            @Value("${job.ingestion.lock.heartbeat:PT5M}") Duration heartbeat,
            @Value("${job.ingestion.lock.heartbeat-retry-delay:PT10S}") Duration retryDelay) {

        this.lockService = lockService;
        this.heartbeat = heartbeat;
        this.retryDelay = retryDelay;

        if (heartbeat == null || heartbeat.isZero() || heartbeat.isNegative()) {
            throw new IllegalArgumentException("job.ingestion.lock.heartbeat must be positive");
        }
        if (lease == null || heartbeat.compareTo(lease) >= 0) {
            throw new IllegalArgumentException(
                    "job.ingestion.lock.heartbeat must be shorter than the lease (" + lease + ")");
        }
        if (retryDelay == null || retryDelay.isZero() || retryDelay.isNegative()) {
            throw new IllegalArgumentException("job.ingestion.lock.heartbeat-retry-delay must be positive");
        }
        if (retryDelay.compareTo(heartbeat) >= 0) {
            throw new IllegalArgumentException(
                    "job.ingestion.lock.heartbeat-retry-delay must be shorter than the heartbeat (" + heartbeat + ")");
        }

        ThreadFactory threadFactory = runnable -> {
            Thread thread = new Thread(runnable, HEARTBEAT_THREAD_NAME);
            thread.setDaemon(true);
            return thread;
        };
        this.executor = Executors.newSingleThreadScheduledExecutor(threadFactory);
    }

    /**
     * Start the heartbeat after successful lock acquisition. The caller must
     * provide the owner id that won the acquisition.
     */
    public synchronized void start(String ownerId) {
        if (ownerId == null || ownerId.isBlank()) {
            throw new IllegalArgumentException("owner must be non-null and non-blank");
        }
        // The distributed lock guarantees a single run per process, so a stale
        // heartbeat can only be a previous run that was not closed. Reset it.
        if (running) {
            stopInternal();
        }
        owner.set(ownerId);
        ownershipLost.set(false);
        failureReason.set("");
        lastRenewalError.set("");
        running = true;
        heartbeatFuture = executor.scheduleWithFixedDelay(
                this::doHeartbeat, 0, heartbeat.toMillis(), TimeUnit.MILLISECONDS);
    }

    /** Internal heartbeat loop iteration. */
    private void doHeartbeat() {
        synchronized (renewalMonitor) {
            if (!running || ownershipLost.get()) {
                return;
            }
            String currentOwner = owner.get();
            if (currentOwner == null) {
                return;
            }
            if (renewWithRetry(currentOwner)) {
                return;
            }
            loseOwnership("Lease renewal failed after retry for owner " + currentOwner
                    + (lastRenewalError.get().isBlank() ? "" : ": " + lastRenewalError.get()));
        }
    }

    private boolean renewWithRetry(String ownerId) {
        if (tryRenew(ownerId)) {
            return true;
        }
        // A renewal attempt may fail because a protected write holds the row lock
        // briefly; retry once after the configured delay before declaring loss.
        if (!running) {
            return true;
        }
        if (!sleep(retryDelay.toMillis())) {
            return true; // interrupted by shutdown
        }
        if (!running) {
            return true;
        }
        return tryRenew(ownerId);
    }

    private boolean tryRenew(String ownerId) {
        try {
            boolean renewed = lockService.renew(JobIngestionLockService.INGESTION_LOCK, ownerId);
            if (!renewed) {
                lastRenewalError.set("renewal rejected (owner changed or lock missing)");
            }
            return renewed;
        } catch (Exception ex) {
            lastRenewalError.set(ex.getMessage());
            log.debug("Lease renewal attempt failed for owner {}: {}", ownerId, ex.getMessage());
            return false;
        }
    }

    private static boolean sleep(long millis) {
        try {
            Thread.sleep(Math.max(1L, millis));
            return true;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Mark ownership as lost with a reason and stop the heartbeat loop. */
    private void loseOwnership(String reason) {
        ownershipLost.set(true);
        failureReason.set(reason);
        ScheduledFuture<?> future = heartbeatFuture;
        if (future != null) {
            future.cancel(false);
            heartbeatFuture = null;
        }
        log.warn("Ingestion lease ownership lost: {}", reason);
    }

    /** Check whether ownership has been lost. */
    public boolean isOwnershipLost() {
        return ownershipLost.get();
    }

    /** Return the failure reason, or empty string while ownership is still held. */
    public String failureReason() {
        return failureReason.get();
    }

    /** Assert that ownership is still held; throw if it is not. */
    public void assertOwner() {
        if (ownershipLost.get()) {
            String reason = failureReason.get();
            throw new OwnershipLostException(reason.isEmpty() ? "Lease ownership lost" : reason);
        }
    }

    private void stopInternal() {
        running = false;
        ScheduledFuture<?> future = heartbeatFuture;
        heartbeatFuture = null;
        if (future != null) {
            future.cancel(true);
        }
        // Wait for an in-flight renewal to finish. Closing the heartbeat must be a
        // hard barrier before the lock is released: otherwise a renewal that commits
        // after release would extend the lease of a run that already finished.
        synchronized (renewalMonitor) {
            // Barrier only - nothing else to do.
        }
        owner.set(null);
    }

    /**
     * Idempotent shutdown: cancels the heartbeat and waits for any in-flight
     * renewal. Safe to call multiple times or when the heartbeat never started.
     */
    public synchronized void close() {
        stopInternal();
    }

    /** Releases the executor when the application context shuts down. */
    @PreDestroy
    public synchronized void shutdown() {
        stopInternal();
        executor.shutdownNow();
    }

    /** Exception thrown when a worker loses lease ownership during processing. */
    public static class OwnershipLostException extends JobIngestionOwnershipException {
        public OwnershipLostException(String message) {
            super(message);
        }
    }
}
