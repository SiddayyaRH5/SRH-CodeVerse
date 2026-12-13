package com.srhcodeverse.backend.jobs.service;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * Decides whether a posting is suitable for the India-focused Jobs feed.
 *
 * Structured location fields are used first. Description text is only consulted
 * for remote eligibility, using explicit phrases, so a company merely mentioning
 * India cannot make an international-only job eligible.
 *
 * Outcomes are explicit: unknown locations are never converted into India
 * eligibility.
 */
@Component
public class JobLocationEligibility {

    public enum Outcome { INDIA_ELIGIBLE, INTERNATIONAL_ONLY, LOCATION_UNVERIFIED }

    public record Result(Outcome outcome, String reason) {
    }

    private static final List<String> INDIA_LOCATIONS = List.of(
            "india", "bengaluru", "bangalore", "mumbai", "hyderabad", "chennai", "pune", "kolkata",
            "noida", "gurgaon", "gurugram", "mysuru", "mysore", "mangaluru", "mangalore",
            "coimbatore", "kochi", "cochin", "thiruvananthapuram", "trivandrum", "ahmedabad",
            "jaipur", "indore", "chandigarh", "karnataka", "maharashtra", "telangana",
            "tamil nadu", "kerala", "uttar pradesh", "haryana", "west bengal", "gujarat",
            "rajasthan", "madhya pradesh", "andhra pradesh", "punjab", "odisha", "goa");

    private static final List<String> FOREIGN_LOCATIONS = List.of(
            "united states", "usa", "u.s.", "us only", "canada", "united kingdom", "uk",
            "europe", "netherlands", "amsterdam", "germany", "berlin", "munich", "france", "paris",
            "japan", "tokyo", "singapore", "australia", "sydney", "dubai", "united arab emirates",
            "uae", "brazil", "mexico", "spain", "madrid", "italy", "poland", "sweden", "switzerland",
            "california", "san jose", "san francisco", "new york", "seattle", "austin", "boston",
            "chicago", "toronto", "london", "dublin", "tel aviv", "israel");

    private static final List<String> INDIA_REMOTE_PHRASES = List.of(
            "remote in india", "remote india", "remote (india)", "remote - india", "india remote",
            "anywhere in india", "open to candidates in india", "must reside in india",
            "must be based in india", "based in india", "located in india", "candidates in india",
            "applicants in india");

    private static final List<String> FOREIGN_REMOTE_PHRASES = List.of(
            "remote in the us", "remote in us", "us remote", "remote (us)", "remote - us",
            "remote - united states", "must be located in the us", "must reside in the us",
            "only candidates in the united states", "us-based only", "remote in europe",
            "europe remote", "must be based in europe", "remote in canada", "remote in the uk",
            "must be authorized to work in the us");

    private static final List<String> WORLDWIDE_PHRASES = List.of(
            "worldwide", "anywhere in the world", "work from anywhere", "globally remote",
            "remote globally", "fully remote worldwide");

    public Result classify(String location, String workplaceType, Boolean isRemote, String description) {
        String loc = normalize(location);
        String descriptor = normalize(description);
        boolean remote = Boolean.TRUE.equals(isRemote) || "remote".equals(normalize(workplaceType))
                || contains(loc, List.of("remote"));

        if (contains(loc, INDIA_LOCATIONS)) {
            return new Result(Outcome.INDIA_ELIGIBLE, "Location states an Indian city, state or country");
        }
        if (remote) {
            if (contains(descriptor, INDIA_REMOTE_PHRASES)) {
                return new Result(Outcome.INDIA_ELIGIBLE, "Remote role explicitly open to India-based applicants");
            }
            if (contains(loc, FOREIGN_LOCATIONS) || contains(descriptor, FOREIGN_REMOTE_PHRASES)) {
                return new Result(Outcome.INTERNATIONAL_ONLY, "Remote role restricted to a non-India region");
            }
            if (contains(descriptor, WORLDWIDE_PHRASES)) {
                return new Result(Outcome.INDIA_ELIGIBLE, "Remote role explicitly open worldwide");
            }
            return new Result(Outcome.LOCATION_UNVERIFIED, "Remote eligibility for India could not be established");
        }
        if (contains(loc, FOREIGN_LOCATIONS)) {
            return new Result(Outcome.INTERNATIONAL_ONLY, "On-site or hybrid role outside India");
        }
        return new Result(Outcome.LOCATION_UNVERIFIED, "Location could not be established reliably");
    }

    private static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    /** Whole-word/phrase matching prevents false positives inside larger words. */
    private static boolean contains(String text, List<String> phrases) {
        if (text.isEmpty()) return false;
        for (String phrase : phrases) {
            String pattern = "(?<![a-z0-9])" + java.util.regex.Pattern.quote(phrase) + "(?![a-z0-9])";
            if (java.util.regex.Pattern.compile(pattern).matcher(text).find()) {
                return true;
            }
        }
        return false;
    }
}
