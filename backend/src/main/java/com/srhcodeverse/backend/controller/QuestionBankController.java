package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.AssessmentDtos;
import com.srhcodeverse.backend.dto.AssessmentRequests;
import com.srhcodeverse.backend.service.AssessmentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Trainer-owned reusable question bank. */
@RestController
@RequestMapping("/api/trainer/question-bank")
@PreAuthorize("hasAnyRole('TRAINER','ADMIN','ORG_ADMIN','SUPER_ADMIN')")
public class QuestionBankController {

    private final AssessmentService service;

    public QuestionBankController(AssessmentService service) {
        this.service = service;
    }

    @GetMapping
    public List<AssessmentDtos.BankItem> list(Authentication authentication) {
        return service.listBank(authentication.getName());
    }

    @PostMapping
    public AssessmentDtos.BankItem create(@Valid @RequestBody AssessmentRequests.BankItem request,
                                          Authentication authentication) {
        return service.createBankItem(request, authentication.getName());
    }

    @DeleteMapping("/{bankItemId}")
    public ResponseEntity<Void> delete(@PathVariable Long bankItemId, Authentication authentication) {
        service.deleteBankItem(bankItemId, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
