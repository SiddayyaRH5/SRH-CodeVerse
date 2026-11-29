package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.config.GeminiMentorConfig;
import com.srhcodeverse.backend.dto.GeminiMentorRequest;
import com.srhcodeverse.backend.dto.GeminiMentorResponse;
import com.srhcodeverse.backend.dto.GeminiMentorStatus;
import com.srhcodeverse.backend.service.GeminiMentorService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Authenticated entry points for the real Gemini Code Mentor. */
@RestController
public class GeminiMentorController {

    private final GeminiMentorService mentorService;
    private final GeminiMentorConfig mentorConfig;

    public GeminiMentorController(GeminiMentorService mentorService, GeminiMentorConfig mentorConfig) {
        this.mentorService = mentorService;
        this.mentorConfig = mentorConfig;
    }

    @PreAuthorize("hasAnyRole('STUDENT','TRAINER')")
    @PostMapping("/api/ai/mentor/chat")
    public GeminiMentorResponse chat(@RequestBody GeminiMentorRequest request) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return mentorService.chat(username, request);
    }

    /** Reports only non-secret flags: no key value, tokens or provider errors. */
    @PreAuthorize("hasAnyRole('STUDENT','TRAINER')")
    @GetMapping("/api/ai/mentor/status")
    public GeminiMentorStatus status() {
        return new GeminiMentorStatus(
                mentorConfig.isConfigured(),
                mentorConfig.isEnabled(),
                mentorConfig.hasApiKey(),
                mentorConfig.isFreeTierOnly(),
                mentorConfig.model(),
                mentorConfig.statusReason(),
                mentorConfig.aiProvider(),
                mentorConfig.isGroqEnabled() && mentorConfig.hasGroqKey(),
                mentorConfig.isConfigured(),
                mentorConfig.aiFallbackMode());
    }
}
