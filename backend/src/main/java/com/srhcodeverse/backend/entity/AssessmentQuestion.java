package com.srhcodeverse.backend.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 * One question of an assessment. Options and the answer key are stored as JSON
 * strings and are never returned by student APIs before result release.
 */
@Entity
@Table(name = "assessment_questions",
        indexes = @Index(name = "idx_assessment_question_assessment", columnList = "assessment_id"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AssessmentQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assessment_id", nullable = false)
    private Assessment assessment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Type type;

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

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder;

    public enum Type { SINGLE_CHOICE, MULTIPLE_SELECT, TRUE_FALSE, SHORT_ANSWER, FILL_BLANK }
}
