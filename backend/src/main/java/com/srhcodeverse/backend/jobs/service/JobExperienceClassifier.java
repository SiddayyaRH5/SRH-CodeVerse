package com.srhcodeverse.backend.jobs.service;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Classifies postings into FRESHER (0-1 years), JUNIOR (1-2 years),
 * EXPERIENCED (>2 years) or EXPERIENCE_NOT_SPECIFIED.
 *
 * Only employer-provided evidence is used: the structured experience years field,
 * then explicit "X-Y years" / "X+ years" / "X years" statements in the experience
 * requirement or description. Titles are deliberately never consulted, so
 * "Associate" or "Engineer I" alone can never make a job look like a fresher role.
 */
@Component
public class JobExperienceClassifier {

    public static final String FRESHER = "FRESHER";
    public static final String JUNIOR = "JUNIOR";
    public static final String EXPERIENCED = "EXPERIENCED";
    public static final String NOT_SPECIFIED = "EXPERIENCE_NOT_SPECIFIED";

    public static final Set<String> CATEGORIES = Set.of(FRESHER, JUNIOR, EXPERIENCED, NOT_SPECIFIED);

    private static final Pattern RANGE = Pattern.compile(
            "(\\d{1,2})\\s*(?:-|–|to)\\s*(\\d{1,2})\\s*\\+?\\s*(?:years?|yrs?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PLUS = Pattern.compile(
            "(\\d{1,2})\\s*\\+\\s*(?:years?|yrs?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SINGLE = Pattern.compile(
            "(\\d{1,2})\\s*(?:years?|yrs?)", Pattern.CASE_INSENSITIVE);

    public String classify(Integer requiredExperienceYears, String experienceText,
                           String description, String employmentType) {
        if (requiredExperienceYears != null) {
            if (requiredExperienceYears <= 1) return FRESHER;
            if (requiredExperienceYears <= 2) return JUNIOR;
            return EXPERIENCED;
        }
        int[] range = parseRange(experienceText);
        if (range == null) range = parseRange(description);
        if (range != null) {
            int min = range[0];
            int max = range[1];
            if (max <= 1) return FRESHER;
            if (min >= 1 && max <= 2) return JUNIOR;
            // A mixed range such as 0-2 spans both bands: do not mislabel it.
            if (min == 0) return NOT_SPECIFIED;
            return EXPERIENCED;
        }
        // Employer-provided employment type, never the title.
        if (employmentType != null && employmentType.equalsIgnoreCase("INTERNSHIP")) {
            return FRESHER;
        }
        return NOT_SPECIFIED;
    }

    /** {min,max} of the first explicit range/single statement, or null. */
    public int[] parseRange(String text) {
        if (text == null || text.isBlank()) return null;
        Matcher range = RANGE.matcher(text);
        if (range.find()) return new int[]{Integer.parseInt(range.group(1)), Integer.parseInt(range.group(2))};
        Matcher plus = PLUS.matcher(text);
        if (plus.find()) return new int[]{Integer.parseInt(plus.group(1)), Integer.MAX_VALUE};
        Matcher single = SINGLE.matcher(text);
        if (single.find()) {
            int years = Integer.parseInt(single.group(1));
            return new int[]{years, years};
        }
        return null;
    }
    /** Smallest explicitly stated year requirement, or null when none is stated. */
    public Integer parseMinimumYears(String text) {
        if (text == null || text.isBlank()) return null;
        Matcher range = RANGE.matcher(text);
        if (range.find()) return Integer.parseInt(range.group(1));
        Matcher plus = PLUS.matcher(text);
        if (plus.find()) return Integer.parseInt(plus.group(1));
        Matcher single = SINGLE.matcher(text);
        if (single.find()) return Integer.parseInt(single.group(1));
        return null;
    }

    public String normalizeFilter(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return CATEGORIES.contains(normalized) ? normalized : null;
    }
}
