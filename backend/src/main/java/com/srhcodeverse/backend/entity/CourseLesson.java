
package com.srhcodeverse.backend.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "course_lessons")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CourseLesson {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(nullable = false)
    private String moduleName;

    @Column(nullable = false)
    private Integer moduleOrder;

    @Column(nullable = false)
    private Integer lessonOrder;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String description;

    @Column(columnDefinition = "TEXT")
    private String lessonContent;

    @Column(length = 1000)
    private String videoUrl;

    @Column(columnDefinition = "TEXT")
    private String codeExample;

    @Column(columnDefinition = "TEXT")
    private String exercise;

    @Column(columnDefinition = "TEXT")
    private String quiz;

    @Column(name = "learning_objectives", columnDefinition = "TEXT")
    private String learningObjectives;

    @Column(name = "common_mistakes", columnDefinition = "TEXT")
    private String commonMistakes;

    @Column(name = "expected_output", columnDefinition = "TEXT")
    private String expectedOutput;

    @Column(columnDefinition = "TEXT")
    private String resources;

    private Integer estimatedMinutes;

    /**
     * Stable module link for the trainer curriculum builder. Nullable so existing
     * lesson rows stay valid; moduleName/moduleOrder remain the student-facing
     * representation and are kept in sync with this module.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "module_id")
    private CourseModule module;

    /** YOUTUBE, VIMEO, DIRECT, or UPLOADED. Nullable for legacy lessons. */
    @Column(name = "video_provider", length = 24)
    private String videoProvider;

    @Column(name = "video_duration_seconds")
    private Integer videoDurationSeconds;

    @Column(name = "video_thumbnail_url", length = 1000)
    private String videoThumbnailUrl;

    /** Private object-storage key (never exposed directly to unauthorized clients). */
    @Column(name = "video_object_key", length = 500)
    private String videoObjectKey;
}
