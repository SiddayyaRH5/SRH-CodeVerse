package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.dto.ProblemPerformanceResponse;
import com.srhcodeverse.backend.dto.RecentSubmissionResponse;
import com.srhcodeverse.backend.dto.TrainerDashboardResponse;
import com.srhcodeverse.backend.entity.Assessment;
import com.srhcodeverse.backend.entity.AssessmentAttempt;
import com.srhcodeverse.backend.entity.Assignment;
import com.srhcodeverse.backend.entity.AssignmentSubmission;
import com.srhcodeverse.backend.entity.Course;
import com.srhcodeverse.backend.entity.CourseProgress;
import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.Submission;
import com.srhcodeverse.backend.entity.TrainerPermission;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.AssessmentAttemptRepository;
import com.srhcodeverse.backend.repository.AssessmentRepository;
import com.srhcodeverse.backend.repository.AssignmentRepository;
import com.srhcodeverse.backend.repository.AssignmentSubmissionRepository;
import com.srhcodeverse.backend.repository.CohortRepository;
import com.srhcodeverse.backend.repository.CourseProgressRepository;
import com.srhcodeverse.backend.repository.ProblemRepository;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.SubmissionRepository;
import com.srhcodeverse.backend.config.CacheProperties;
import com.srhcodeverse.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TrainerDashboardService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final ProblemRepository problemRepository;
    private final SubmissionRepository submissionRepository;
    private final CourseManagementService courseManagement;
    private final CourseProgressRepository progressRepository;
    private final AssignmentRepository assignmentRepository;
    private final AssignmentSubmissionRepository assignmentSubmissionRepository;
    private final AssessmentRepository assessmentRepository;
    private final AssessmentAttemptRepository assessmentAttemptRepository;
    private final CohortRepository cohortRepository;
    private final TrainerPermissionService permissionService;
    @Autowired(required = false)
    private HybridCacheService hybridCacheService;

    public TrainerDashboardService(UserRepository userRepository,
                                   RoleRepository roleRepository,
                                   ProblemRepository problemRepository,
                                   SubmissionRepository submissionRepository,
                                   CourseManagementService courseManagement,
                                   CourseProgressRepository progressRepository,
                                   AssignmentRepository assignmentRepository,
                                   AssignmentSubmissionRepository assignmentSubmissionRepository,
                                   AssessmentRepository assessmentRepository,
                                   AssessmentAttemptRepository assessmentAttemptRepository,
                                   CohortRepository cohortRepository,
                                   TrainerPermissionService permissionService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.problemRepository = problemRepository;
        this.submissionRepository = submissionRepository;
        this.courseManagement = courseManagement;
        this.progressRepository = progressRepository;
        this.assignmentRepository = assignmentRepository;
        this.assignmentSubmissionRepository = assignmentSubmissionRepository;
        this.assessmentRepository = assessmentRepository;
        this.assessmentAttemptRepository = assessmentAttemptRepository;
        this.cohortRepository = cohortRepository;
        this.permissionService = permissionService;
    }

    public TrainerDashboardResponse getDashboard(String username) {
        User actor = userRepository.findByUsername(username).orElse(null);
        if (hybridCacheService == null || actor == null) {
            return loadTrainerDashboard(username, actor);
        }
        String key = CacheInvalidationService.trainerDashboardKey(actor.getId());
        return hybridCacheService.getOrLoad(
                CacheProperties.DASHBOARD_TRAINER,
                key,
                TrainerDashboardResponse.class,
                () -> loadTrainerDashboard(username, actor));
    }

    private TrainerDashboardResponse loadTrainerDashboard(String username, User actor) {
        Role studentRole = roleRepository.findByName("STUDENT")
                .orElseThrow(() -> new IllegalStateException("STUDENT role not seeded"));

        LocalDateTime startOfToday = LocalDate.now().atStartOfDay();
        long totalStudents;
        long totalProblems;
        long totalSubmissions;
        long totalPassed;
        long activeToday;
        long solvedToday;
        long submissionsToday;

        if (actor != null && !TrainerPermissionService.isAdminRole(actor)) {
            List<Course> managed = courseManagement.coursesManagedBy(actor);
            Set<User> scopedStudents = scopedStudentsFor(managed);
            totalStudents = scopedStudents.size();
            totalProblems = problemRepository.countByCreatedBy(actor);
            if (scopedStudents.isEmpty()) {
                totalSubmissions = 0;
                totalPassed = 0;
                activeToday = 0;
                solvedToday = 0;
                submissionsToday = 0;
            } else {
                totalSubmissions = submissionRepository.countByStudentIn(scopedStudents);
                totalPassed = submissionRepository.countByStudentInAndStatus(scopedStudents, Submission.Status.PASSED);
                activeToday = submissionRepository.countActiveStudentsIn(scopedStudents, startOfToday);
                solvedToday = submissionRepository.countByStudentInAndStatusAndSubmittedAtAfter(
                        scopedStudents, Submission.Status.PASSED, startOfToday);
                submissionsToday = submissionRepository.countTodaysSubmissionsForStudents(scopedStudents, startOfToday);
            }
        } else {
            totalStudents = userRepository.countByRole(studentRole);
            totalProblems = problemRepository.count();
            totalSubmissions = submissionRepository.count();
            totalPassed = submissionRepository.countByStatus(Submission.Status.PASSED);
            activeToday = submissionRepository.countActiveStudents(startOfToday);
            solvedToday = submissionRepository.countByStatusAndSubmittedAtAfter(Submission.Status.PASSED, startOfToday);
            submissionsToday = submissionRepository.countTodaysSubmissions(startOfToday);
        }

        double successRate = totalSubmissions == 0 ? 0.0 : (totalPassed * 100.0) / totalSubmissions;

        return TrainerDashboardResponse.builder()
                .username(username)
                .totalProblems(totalProblems)
                .totalStudents(totalStudents)
                .totalSubmissions(totalSubmissions)
                .successRate(Math.round(successRate * 10) / 10.0)
                .activeToday(activeToday)
                .solvedToday(solvedToday)
                .submissionsToday(submissionsToday)
                .build();
    }

    /** Real assigned-course overview stats for the Trainer Studio dashboard. */
    @Transactional(readOnly = true)
    public Map<String, Object> getAssignedOverview(String username) {
        User actor = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        List<Course> managed = courseManagement.coursesManagedBy(actor);
        TrainerPermission perms = permissionService.effectivePermissions(actor);

        long publishedCourses = managed.stream().filter(c -> !Boolean.TRUE.equals(c.getArchived()) && Boolean.TRUE.equals(c.getPublished())).count();
        long draftCourses = managed.stream().filter(c -> !Boolean.TRUE.equals(c.getArchived()) && !Boolean.TRUE.equals(c.getPublished())).count();
        long enrolledStudents = managed.isEmpty() ? 0 : progressRepository.countDistinctStudentsByCourseIn(managed);
        long pendingAssignments = 0;
        long totalAssignments = 0;
        long totalAssessments = 0;
        long pendingQuizGrading = 0;
        for (Course course : managed) {
            List<Assignment> assignments = assignmentRepository.findByCourseOrderByCreatedAtDesc(course);
            totalAssignments += assignments.size();
            for (Assignment a : assignments) {
                pendingAssignments += assignmentSubmissionRepository.countByAssignmentAndStatus(a, AssignmentSubmission.Status.SUBMITTED);
            }
            List<Assessment> assessments = assessmentRepository.findByCourseOrderByCreatedAtDesc(course);
            totalAssessments += assessments.size();
            for (Assessment as : assessments) {
                pendingQuizGrading += assessmentAttemptRepository.findByAssessmentOrderByStartedAtDesc(as).stream()
                        .filter(att -> att.getStatus() == AssessmentAttempt.Status.SUBMITTED)
                        .count();
            }
        }
        long cohorts = managed.isEmpty() ? 0 : cohortRepository.countByCourseIn(managed);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("username", username);
        out.put("assignedCourses", managed.size());
        out.put("publishedCourses", publishedCourses);
        out.put("draftCourses", draftCourses);
        out.put("enrolledStudents", enrolledStudents);
        out.put("totalAssignments", totalAssignments);
        out.put("pendingAssignmentsToGrade", pendingAssignments);
        out.put("totalAssessments", totalAssessments);
        out.put("pendingQuizAttemptsToGrade", pendingQuizGrading);
        out.put("cohorts", cohorts);
        out.put("permissions", permissionService.toMap(perms));
        out.put("courses", managed.stream().limit(8).map(courseManagement::courseView).toList());
        return out;
    }

    @Transactional(readOnly = true)
    public List<RecentSubmissionResponse> getRecentSubmissions(String username) {
        User actor = userRepository.findByUsername(username).orElse(null);
        List<Submission> submissions;
        if (actor != null && !TrainerPermissionService.isAdminRole(actor)) {
            Set<User> scopedStudents = scopedStudentsFor(courseManagement.coursesManagedBy(actor));
            if (scopedStudents.isEmpty()) {
                return List.of();
            }
            submissions = submissionRepository.findTop10ByStudentInOrderBySubmittedAtDesc(scopedStudents);
        } else {
            submissions = submissionRepository.findTop10ByOrderBySubmittedAtDesc();
        }
        return submissions.stream()
                .map(s -> RecentSubmissionResponse.builder()
                        .studentUsername(s.getStudent().getUsername())
                        .problemTitle(s.getProblem().getTitle())
                        .status(s.getStatus().name())
                        .submittedAt(s.getSubmittedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ProblemPerformanceResponse> getProblemPerformance(String username) {
        User actor = userRepository.findByUsername(username).orElse(null);
        List<Object[]> rows;
        if (actor != null && !TrainerPermissionService.isAdminRole(actor)) {
            Set<User> scopedStudents = scopedStudentsFor(courseManagement.coursesManagedBy(actor));
            if (scopedStudents.isEmpty()) {
                return List.of();
            }
            rows = submissionRepository.getAttemptsAndPassesByProblemForStudents(scopedStudents);
        } else {
            rows = submissionRepository.getAttemptsAndPassesByProblem();
        }
        return rows.stream()
                .map(row -> {
                    String title = String.valueOf(row[0]);
                    long total = ((Number) row[1]).longValue();
                    long passed = row[2] == null ? 0L : ((Number) row[2]).longValue();
                    double rate = total == 0 ? 0.0 : (passed * 100.0) / total;
                    return ProblemPerformanceResponse.builder()
                            .problemTitle(title)
                            .successRate(Math.round(rate * 10) / 10.0)
                            .totalAttempts(total)
                            .build();
                })
                .sorted((a, b) -> Double.compare(b.getSuccessRate(), a.getSuccessRate()))
                .collect(Collectors.toList());
    }

    private Set<User> scopedStudentsFor(List<Course> managedCourses) {
        if (managedCourses == null || managedCourses.isEmpty()) {
            return Set.of();
        }
        Set<User> students = new HashSet<>();
        for (CourseProgress progress : progressRepository.findByCourseIn(managedCourses)) {
            if (progress.getUser() != null) {
                students.add(progress.getUser());
            }
        }
        return students;
    }
}