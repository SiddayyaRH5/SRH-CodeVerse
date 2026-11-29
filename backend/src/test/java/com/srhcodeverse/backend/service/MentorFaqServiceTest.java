package com.srhcodeverse.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies the curated knowledge base works with no external configuration. */
class MentorFaqServiceTest {

    private MentorFaqService faq;

    @BeforeEach
    void setUp() {
        faq = new MentorFaqService();
    }

    @Test
    void coversAllRequiredCategories() {
        List<String> categories = faq.categories();
        for (String required : List.of("Java", "DSA", "SQL", "Spring Boot", "React", "Interview", "Career")) {
            assertTrue(categories.contains(required), "missing category " + required);
            assertFalse(faq.suggestions(required).isEmpty(), "no suggestions for " + required);
        }
    }

    @Test
    void matchesQuestionsByKeywordAndIgnoresCaseAndPunctuation() {
        MentorFaqService.Match match = faq.find("Can you explain SQL JOINS with examples??");
        assertNotNull(match);
        assertEquals("SQL", match.category());
        assertTrue(match.answer().toLowerCase(Locale.ROOT).contains("inner join"));
    }

    @Test
    void matchesCoreTopicsAcrossTechnologies() {
        assertCategory("Explain inheritance and polymorphism in Java", "Java");
        assertCategory("How do I use React hooks and useEffect?", "React");
        assertCategory("What is dependency injection in Spring Boot?", "Spring Boot");
        assertCategory("Give me 5 Java interview questions", "Interview");
        assertCategory("Help me with resume guidance for placements", "Career");
        assertCategory("Explain time and space complexity", "DSA");
    }

    @Test
    void predefinedAnswersIncludeConcreteExplanationsAndExamples() {
        for (String question : List.of(
                "Explain Java OOP with examples.",
                "Explain SQL joins.",
                "Explain Spring Boot architecture.",
                "Explain React hooks.",
                "Create a DSA learning roadmap.")) {
            MentorFaqService.Match match = faq.find(question);
            assertNotNull(match, "no match for " + question);
            assertTrue(match.answer().length() > 80, "answer too short for " + question);
        }
    }

    @Test
    void unknownQuestionDoesNotInventAnAnswer() {
        assertEquals(null, faq.find("What is the price of Bitcoin in 2031?"));
        assertEquals(null, faq.find(""));
    }

    private void assertCategory(String question, String category) {
        MentorFaqService.Match match = faq.find(question);
        assertNotNull(match, "no match for " + question);
        assertEquals(category, match.category());
    }
}
