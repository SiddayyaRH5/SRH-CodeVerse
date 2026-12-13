package com.srhcodeverse.backend.jobs.source;

import com.srhcodeverse.backend.jobs.entity.JobPosting;

/**
 * Optional re-check of the original source before expiring a job.
 * The default implementation cannot verify externally hosted postings safely,
 * so it reports UNKNOWN and the 14-day policy applies.
 */
public interface JobSourceVerifier {

    enum State { OPEN, CLOSED, UNKNOWN, UNAVAILABLE }

    State verify(JobPosting job);
}
