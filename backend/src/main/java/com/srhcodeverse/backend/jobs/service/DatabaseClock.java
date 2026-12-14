package com.srhcodeverse.backend.jobs.service;

import java.time.LocalDateTime;

/**
 * Source of time for distributed lock decisions. The production implementation
 * reads the time from the same database that stores the lock, removing
 * per-instance JVM clock skew from ownership decisions.
 */
@FunctionalInterface
public interface DatabaseClock {

    LocalDateTime now();
}
