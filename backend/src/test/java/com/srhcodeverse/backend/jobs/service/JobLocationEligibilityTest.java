package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.jobs.service.JobLocationEligibility.Outcome;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** India-focused location eligibility, separated from experience classification. */
class JobLocationEligibilityTest {

    private final JobLocationEligibility eligibility = new JobLocationEligibility();

    private Outcome of(String location, String workplaceType, Boolean remote, String description) {
        return eligibility.classify(location, workplaceType, remote, description).outcome();
    }

    @Test
    void indianCitiesAndStatesAreEligible() {
        for (String location : new String[]{"Bengaluru", "Bangalore", "Mumbai", "Hyderabad", "Chennai",
                "Pune", "Karnataka", "Telangana", "Remote, India"}) {
            assertEquals(Outcome.INDIA_ELIGIBLE, of(location, null, false, null), location);
        }
    }

    @Test
    void indiaEligibleRemoteRolesAreAccepted() {
        assertEquals(Outcome.INDIA_ELIGIBLE, of("Remote", "Remote", true,
                "This role is remote in India."));
        assertEquals(Outcome.INDIA_ELIGIBLE, of("Remote", "Remote", true,
                "Open to candidates in India."));
        assertEquals(Outcome.INDIA_ELIGIBLE, of("Anywhere", "Remote", true,
                "Fully remote, worldwide applicants welcome."));
    }

    @Test
    void nonIndiaRestrictedRemoteRolesAreRejected() {
        assertEquals(Outcome.INTERNATIONAL_ONLY, of("Remote - United States", "Remote", true, null));
        assertEquals(Outcome.INTERNATIONAL_ONLY, of("Remote", "Remote", true,
                "Must be located in the US."));
        assertEquals(Outcome.INTERNATIONAL_ONLY, of("Remote - Europe", "Remote", true, null));
    }

    @Test
    void onSiteAndHybridRolesOutsideIndiaAreRejected() {
        assertEquals(Outcome.INTERNATIONAL_ONLY, of("San Jose, CA", "OnSite", false, null));
        assertEquals(Outcome.INTERNATIONAL_ONLY, of("Amsterdam, Netherlands", "Hybrid", false, null));
        assertEquals(Outcome.INTERNATIONAL_ONLY, of("Tokyo, Japan", null, false, null));
    }

    @Test
    void missingOrAmbiguousLocationsAreUnverified() {
        assertEquals(Outcome.LOCATION_UNVERIFIED, of(null, null, false, null));
        assertEquals(Outcome.LOCATION_UNVERIFIED, of("", null, false, null));
        assertEquals(Outcome.LOCATION_UNVERIFIED, of("Global", null, false, null));
        assertEquals(Outcome.LOCATION_UNVERIFIED, of("Remote", "Remote", true, "Join our global team."));
    }

    @Test
    void indiaMentionedInADescriptionDoesNotMakeAnOnSiteForeignJobEligible() {
        assertEquals(Outcome.INTERNATIONAL_ONLY,
                of("New York, NY", "OnSite", false, "We serve customers across India and the US."));
    }

    @Test
    void falsePositiveSubstringsAreNotIndia() {
        assertEquals(Outcome.LOCATION_UNVERIFIED, of("Indianapolis, Indiana", "OnSite", false, null));
        assertEquals(Outcome.LOCATION_UNVERIFIED, of("Indiana", null, false, null));
    }

    @Test
    void structuredFieldsMatchTheProviderFixtures() {
        // Ashby AiPrise fixture: Bengaluru, OnSite.
        assertEquals(Outcome.INDIA_ELIGIBLE, of("Bengaluru", "OnSite", false, "Sanitized description."));
        // Lever Hevo fixture: Bangalore, India.
        assertEquals(Outcome.INDIA_ELIGIBLE, of("Bangalore, India", null, false, null));
    }
}
