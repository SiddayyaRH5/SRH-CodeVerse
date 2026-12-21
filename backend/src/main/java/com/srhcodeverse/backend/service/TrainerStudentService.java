package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.dto.AchievementResponse;
import com.srhcodeverse.backend.dto.RecentSubmissionResponse;
import com.srhcodeverse.backend.dto.StudentDetailResponse;
import com.srhcodeverse.backend.dto.StudentSummaryResponse;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseProgress;
import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.Submission;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.CourseProgressRepository;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.StudentAchievementRepository;
import com.srhcodeverse.backend.repository.SubmissionRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class TrainerStudentService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final SubmissionRepository submissionRepository;
    private final StudentAchievementRepository studentAchievementRepository;
    private final CourseManagementService courseManagement;
    private final CourseProgressRepository progressRepository;

    public TrainerStudentService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            SubmissionRepository submissionRepository,
            StudentAchievementRepository studentAchievementRepository,
            CourseManagementService courseManagement,
            CourseProgressRepository progressRepository) {

        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.submissionRepository = submissionRepository;
        this.studentAchievementRepository = studentAchievementRepository;
        this.courseManagement = courseManagement;
        this.progressRepository = progressRepository;
    }

    /** Returns all students for admins, or strictly students enrolled in courses owned/assigned to the trainer. */
    @Transactional(readOnly = true)
    public List<StudentSummaryResponse> getStudentsForActor(String actorUsername) {
        User actor = userRepository.findByUsername(actorUsername)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found"));

        List<User> students;
        if (TrainerPermissionService.isAdminRole(actor)) {
            Role studentRole = roleRepository.findByName("STUDENT")
                    .orElseThrow(() -> new IllegalStateException("STUDENT role not seeded"));
            students = userRepository.findAll().stream()
                    .filter(u -> u.getRole() != null && Objects.equals(u.getRole().getId(), studentRole.getId()))
                    .toList();
        } else {
            List<Course> managed = courseManagement.coursesManagedBy(actor);
            if (managed.isEmpty()) {
                return List.of();
            }
            Map<Long, User> uniqueStudents = new LinkedHashMap<>();
            for (CourseProgress progress : progressRepository.findByCourseIn(managed)) {
                User student = progress.getUser();
                if (student != null) {
                    uniqueStudents.putIfAbsent(student.getId(), student);
                }
            }
            students = List.copyOf(uniqueStudents.values());
        }

        return students.stream()
                .map(s -> {
                    long solved = submissionRepository.countDistinctSolvedProblems(s);
                    long total = submissionRepository.countByStudent(s);
                    var submissions = submissionRepository.findByStudentOrderBySubmittedAtDesc(s);
                    String lastActive = submissions.isEmpty()
                            ? "Never"
                            : submissions.get(0).getSubmittedAt().toString();

                    return StudentSummaryResponse.builder()
                            .username(s.getUsername())
                            .email(s.getEmail())
                            .problemsSolved(solved)
                            .forgeStreakCurrent(s.getForgeStreakCurrent())
                            .forgeStreakLongest(s.getForgeStreakLongest())
                            .totalSubmissions(total)
                            .lastActive(lastActive)
                            .joinedAt(s.getCreatedAt())
                            .build();
                })
                .sorted((a, b) -> Long.compare(b.getProblemsSolved(), a.getProblemsSolved()))
                .collect(Collectors.toList());
    }

    /** Backwards-compatible delegate retained for internal callers. */
    @Transactional(readOnly = true)
    public List<StudentSummaryResponse> getAllStudents() {
        Role studentRole = roleRepository.findByName("STUDENT")
                .orElseThrow(() -> new IllegalStateException("STUDENT role not seeded"));
        return userRepository.findAll().stream()
                .filter(u -> u.getRole() != null && Objects.equals(u.getRole().getId(), studentRole.getId()))
                .map(s -> StudentSummaryResponse.builder()
                        .username(s.getUsername())
                        .email(s.getEmail())
                        .problemsSolved(submissionRepository.countDistinctSolvedProblems(s))
                        .forgeStreakCurrent(s.getForgeStreakCurrent())
                        .forgeStreakLongest(s.getForgeStreakLongest())
                        .totalSubmissions(submissionRepository.countByStudent(s))
                        .joinedAt(s.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public StudentDetailResponse getStudentDetailForActor(String username, String actorUsername) {
        User actor = userRepository.findByUsername(actorUsername)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found"));
        User student = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Student not found"));

        if (!TrainerPermissionService.isAdminRole(actor)) {
            List<Course> managed = courseManagement.coursesManagedBy(actor);
            boolean enrolledInManaged = !managed.isEmpty() && progressRepository.findByCourseIn(managed).stream()
                    .anyMatch(p -> p.getUser() != null && Objects.equals(p.getUser().getId(), student.getId()));
            if (!enrolledInManaged) {
                throw new AccessDeniedException("You can only view students enrolled in your assigned courses");
            }
        }
        return buildStudentDetail(student);
    }

    public StudentDetailResponse getStudentDetail(String username) {
        User student = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Student not found"));
        return buildStudentDetail(student);
    }

    public void assertCanViewStudent(String studentUsername, String actorUsername) {
        User actor = userRepository.findByUsername(actorUsername)
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found"));
        if (TrainerPermissionService.isAdminRole(actor)) return;
        User student = userRepository.findByUsername(studentUsername)
                .orElseThrow(() -> new IllegalArgumentException("Student not found"));
        List<Course> managed = courseManagement.coursesManagedBy(actor);
        boolean enrolled = !managed.isEmpty() && progressRepository.findByCourseIn(managed).stream()
                .anyMatch(p -> p.getUser() != null && Objects.equals(p.getUser().getId(), student.getId()));
        if (!enrolled) {
            throw new AccessDeniedException("You can only view students enrolled in your assigned courses");
        }
    }

    private StudentDetailResponse buildStudentDetail(User student) {
        long solved = submissionRepository.countDistinctSolvedProblems(student);
        long total = submissionRepository.countByStudent(student);
        long passed = submissionRepository.countByStudentAndStatus(student, Submission.Status.PASSED);
        double successRate = total == 0 ? 0.0 : (passed * 100.0) / total;

        List<RecentSubmissionResponse> recent = submissionRepository
                .findTop15ByStudentOrderBySubmittedAtDesc(student)
                .stream()
                .map(s -> RecentSubmissionResponse.builder()
                        .studentUsername(student.getUsername())
                        .problemTitle(s.getProblem().getTitle())
                        .status(s.getStatus().name())
                        .submittedAt(s.getSubmittedAt())
                        .build())
                .collect(Collectors.toList());

        List<AchievementResponse> achievements = studentAchievementRepository
                .findByStudentOrderByEarnedAtDesc(student)
                .stream()
                .map(sa -> AchievementResponse.builder()
                        .code(sa.getAchievement().getCode())
                        .name(sa.getAchievement().getName())
                        .description(sa.getAchievement().getDescription())
                        .icon(sa.getAchievement().getIcon())
                        .earnedAt(sa.getEarnedAt())
                        .build())
                .collect(Collectors.toList());

        return StudentDetailResponse.builder()
                .username(student.getUsername())
                .email(student.getEmail())
                .joinedAt(student.getCreatedAt())
                .problemsSolved(solved)
                .forgeStreakCurrent(student.getForgeStreakCurrent())
                .forgeStreakLongest(student.getForgeStreakLongest())
                .totalSubmissions(total)
                .successRate(Math.round(successRate * 10) / 10.0)
                .recentSubmissions(recent)
                .achievements(achievements)
                .build();
    }
}