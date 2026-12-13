package com.srhcodeverse.backend.jobs.source;

import com.srhcodeverse.backend.jobs.entity.JobPosting;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Aggregates source-specific verification. A CLOSED confirmation wins, OPEN is
 * kept, temporary failures become UNAVAILABLE so valid postings are never
 * expired because of a network error.
 */
@Component
public class CompositeJobSourceVerifier implements JobSourceVerifier {

    private final List<JobSource> sources;

    public CompositeJobSourceVerifier(List<JobSource> sources) {
        this.sources = sources;
    }

    @Override
    public State verify(JobPosting job) {
        State best = State.UNKNOWN;
        boolean unavailable = false;
        for (JobSource source : sources) {
            JobSource.Verification verification;
            try {
                verification = source.verify(job);
            } catch (Exception ex) {
                verification = JobSource.Verification.UNAVAILABLE;
            }
            switch (verification) {
                case CLOSED -> {
                    return State.CLOSED;
                }
                case OPEN -> best = State.OPEN;
                case UNAVAILABLE -> unavailable = true;
                default -> {
                    // keep looking
                }
            }
        }
        if (best == State.OPEN) return State.OPEN;
        return unavailable ? State.UNAVAILABLE : State.UNKNOWN;
    }
}
