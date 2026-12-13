package com.srhcodeverse.backend.jobs.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Experience classification uses employer-provided data only, never titles. */
class JobExperienceClassifierTest {

    private final JobExperienceClassifier classifier = new JobExperienceClassifier();

    @Test
    void structuredYearsDefineTheCategory() {
        assertEquals(JobExperienceClassifier.FRESHER, classifier.classify(0, null, null, "FULL_TIME"));
        assertEquals(JobExperienceClassifier.FRESHER, classifier.classify(1, null, null, "FULL_TIME"));
        assertEquals(JobExperienceClassifier.JUNIOR, classifier.classify(2, null, null, "FULL_TIME"));
        assertEquals(JobExperienceClassifier.EXPERIENCED, classifier.classify(3, null, null, "FULL_TIME"));
    }

    @Test
    void explicitTextIsParsedWhenStructuredYearsAreMissing() {
        assertEquals(JobExperienceClassifier.FRESHER, classifier.classify(null, "0-1 years", null, null));
        assertEquals(JobExperienceClassifier.JUNIOR, classifier.classify(null, "1 to 2 years", null, null));
        assertEquals(JobExperienceClassifier.NOT_SPECIFIED, classifier.classify(null, "0-2 years", null, null),
                "A mixed 0-2 range spans both bands and must not be mislabeled");
        assertEquals(JobExperienceClassifier.EXPERIENCED, classifier.classify(null, "2-3 years", null, null));
        assertEquals(JobExperienceClassifier.EXPERIENCED, classifier.classify(null, "3+ years", null, null));
        assertEquals(JobExperienceClassifier.EXPERIENCED, classifier.classify(null, null, "Requires 10 years of experience", null));
    }

    @Test
    void unknownExperienceIsNeverFresher() {
        assertEquals(JobExperienceClassifier.NOT_SPECIFIED,
                classifier.classify(null, null, "Associate Software Engineer. Engineer I.", "FULL_TIME"));
        assertEquals(JobExperienceClassifier.NOT_SPECIFIED,
                classifier.classify(null, "", "Great opportunity", null));
    }

    @Test
    void paidInternshipsWithoutExperienceAreFresher() {
        assertEquals(JobExperienceClassifier.FRESHER, classifier.classify(null, null, null, "INTERNSHIP"));
        // An explicit requirement still wins over the employment type.
        assertEquals(JobExperienceClassifier.EXPERIENCED, classifier.classify(null, "3+ years", null, "INTERNSHIP"));
    }

    @Test
    void filterNormalizationOnlyAcceptsKnownCategories() {
        assertEquals("FRESHER", classifier.normalizeFilter(" fresher "));
        assertEquals("JUNIOR", classifier.normalizeFilter("JUNIOR"));
        assertNull(classifier.normalizeFilter("SENIOR"));
        assertNull(classifier.normalizeFilter(""));
        assertNull(classifier.normalizeFilter(null));
    }
}
