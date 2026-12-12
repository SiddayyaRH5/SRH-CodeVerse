package com.srhcodeverse.backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Reusable question owned by a trainer, copyable into any of their assessments. */
@Entity
@Table(name = "question_bank_items", indexes = @Index(name = "idx_question_bank_owner", columnList = "owner_id"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class QuestionBankItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private AssessmentQuestion.Type type;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String prompt;

    @Column(name = "options_json", columnDefinition = "TEXT")
    private String optionsJson;

    @Column(name = "correct_answer_json", columnDefinition = "TEXT")
    private String correctAnswerJson;

    @Column(columnDefinition = "TEXT")
    private String explanation;

    @Column(nullable = false)
    @Builder.Default
    private Integer marks = 1;

    @Column(name = "negative_marks", nullable = false)
    @Builder.Default
    private Integer negativeMarks = 0;

    @Column(length = 20)
    private String difficulty;

    @Column(length = 255)
    private String tags;

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = Boolean.TRUE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
