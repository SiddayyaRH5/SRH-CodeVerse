package com.srhcodeverse.backend.jobs.source;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Extensible job-source integration. Implementations must only use sources whose
 * terms permit automated collection, must respect rate limits and must never
 * invent data. A failing source must not stop the other sources.
 */
public interface JobSource {

    String name();

    /** Returns at most {@code limit} raw postings. Throw JobSourceException on failure. */
    List<DiscoveredJob> fetch(int limit) throws JobSourceException;

    /**
     * Source-specific re-check of an already ingested posting. Implementations
     * must return UNKNOWN when they cannot decide and UNAVAILABLE on a temporary
     * network failure (never CLOSED for an error).
     */
    default Verification verify(com.srhcodeverse.backend.jobs.entity.JobPosting job) {
        return Verification.UNKNOWN;
    }

    enum Verification { OPEN, CLOSED, UNKNOWN, UNAVAILABLE }

    /**
     * Raw posting exactly as provided by the source. Optional fields stay null:
     * the validator and the ingestion service never guess missing values.
     */
    record DiscoveredJob(
            String title,
            String company,
            String location,
            String employmentType,
            String workArrangement,
            String experienceRequirement,
            Integer requiredExperienceYears,
            String description,
            String applyUrl,
            String sourceUrl,
            String externalId,
            BigDecimal salaryMin,
            BigDecimal salaryMax,
            String currency,
            LocalDateTime postedAt,
            LocalDateTime applicationDeadline,
            String skills) {
    }

    class JobSourceException extends Exception {
        public JobSourceException(String message) {
            super(message);
        }

        public JobSourceException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
