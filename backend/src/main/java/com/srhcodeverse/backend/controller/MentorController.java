package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.GeminiMentorRequest;
import com.srhcodeverse.backend.dto.MentorAnswer;
import com.srhcodeverse.backend.service.HybridMentorService;
import com.srhcodeverse.backend.service.MentorFaqService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Hybrid mentor: curated FAQ always available, live AI only with consent. */
@RestController
public class MentorController {

    private final HybridMentorService mentorService;
    private final MentorFaqService faqService;

    public MentorController(HybridMentorService mentorService, MentorFaqService faqService) {
        this.mentorService = mentorService;
        this.faqService = faqService;
    }

    @PreAuthorize("hasAnyRole('STUDENT','TRAINER')")
    @PostMapping("/api/ai/mentor/ask")
    public MentorAnswer ask(@RequestBody GeminiMentorRequest request) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return mentorService.ask(username, request);
    }

    @PreAuthorize("hasAnyRole('STUDENT','TRAINER')")
    @GetMapping("/api/ai/mentor/topics")
    public Map<String, List<String>> topics() {
        List<String> categories = faqService.categories();
        return Map.of("categories", categories, "suggestions", faqService.suggestions(""));
    }
}
