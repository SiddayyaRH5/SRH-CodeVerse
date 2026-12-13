package com.srhcodeverse.backend.jobs.source;

import com.srhcodeverse.backend.jobs.entity.JobPosting;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** CLOSED wins, temporary failures never become CLOSED. */
class CompositeJobSourceVerifierTest {

    private static class StubSource implements JobSource {
        private final Verification verification;
        private final boolean throwsError;

        StubSource(Verification verification, boolean throwsError) {
            this.verification = verification;
            this.throwsError = throwsError;
        }

        @Override
        public String name() {
            return "stub";
        }

        @Override
        public List<DiscoveredJob> fetch(int limit) {
            return List.of();
        }

        @Override
        public Verification verify(JobPosting job) {
            if (throwsError) throw new IllegalStateException("network down");
            return verification;
        }
    }

    private final JobPosting job = JobPosting.builder().title("Java Developer").build();

    private JobSourceVerifier.State stateOf(JobSource... sources) {
        return new CompositeJobSourceVerifier(List.of(sources)).verify(job);
    }

    @Test
    void closedWinsOverOpen() {
        assertEquals(JobSourceVerifier.State.CLOSED,
                stateOf(new StubSource(JobSource.Verification.OPEN, false),
                        new StubSource(JobSource.Verification.CLOSED, false)));
    }

    @Test
    void openIsKeptWhenNoSourceConfirmsClosure() {
        assertEquals(JobSourceVerifier.State.OPEN,
                stateOf(new StubSource(JobSource.Verification.OPEN, false),
                        new StubSource(JobSource.Verification.UNKNOWN, false)));
    }

    @Test
    void exceptionsBecomeUnavailableNotClosed() {
        assertEquals(JobSourceVerifier.State.UNAVAILABLE,
                stateOf(new StubSource(JobSource.Verification.UNKNOWN, true)));
    }

    @Test
    void unknownWhenNothingIsKnown() {
        assertEquals(JobSourceVerifier.State.UNKNOWN,
                stateOf(new StubSource(JobSource.Verification.UNKNOWN, false)));
    }
}
