package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.GeminiMentorRequest;
import com.srhcodeverse.backend.dto.GeminiMentorResponse;
import com.srhcodeverse.backend.service.GeminiMentorService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Authenticated entry point for the real Gemini Code Mentor. */
@RestController
public class GeminiMentorController {

    private final GeminiMentorService mentorService;

    public GeminiMentorController(GeminiMentorService mentorService) {
        this.mentorService = mentorService;
    }

    @PreAuthorize("hasAnyRole('STUDENT','TRAINER')")
    @PostMapping("/api/ai/mentor/chat")
    public GeminiMentorResponse chat(@RequestBody GeminiMentorRequest request) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return mentorService.chat(username, request);
    }
}
