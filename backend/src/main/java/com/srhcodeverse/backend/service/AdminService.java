package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.entity.*;
import com.srhcodeverse.backend.jobs.entity.JobApplication;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.repository.JobApplicationRepository;
import com.srhcodeverse.backend.jobs.repository.JobPostingRepository;
import com.srhcodeverse.backend.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Core administrator service powering the KodingTree Admin Console.
 * All mutations are audited in {@code security_audit_events}, and no passwords,
 * hashes, or raw secret tokens are returned outside one-time invite creation.
 */
@Service
public class AdminService {

    private static final List<String> STUDENT_ROLES = List.of("STUDENT");
    private static final List<String> TRAINER_ROLES = List.of("TRAINER");
    private static final List<String> ADMIN_ROLES = List.of("ADMIN");
    private static final Set<String> VALID_ACCOUNT_STATUSES = Set.of("ACTIVE", "SUSPENDED", "DEACTIVATED");
    private static final Set<String> VALID_AUDIENCES = Set.of("ALL", "STUDENT", "TRAINER", "ADMIN");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final CourseRepository courseRepository;
    private final CourseProgressRepository progressRepository;
    private final CourseTrainerAssignmentRepository assignmentRepository;
    private final TrainerPermissionRepository permissionRepository;
    private final TrainerInvitationRepository invitationRepository;
    private final CompanyRepository companyRepository;
    private final JobCategoryRepository jobCategoryRepository;
    private final CourseCategoryRepository courseCategoryRepository;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final PaymentOrderRepository paymentOrderRepository;
    private final AnnouncementRepository announcementRepository;
    private final NotificationRepository notificationRepository;
    private final SecurityAuditEventRepository auditEventRepository;
    private final PlatformSettingRepository settingRepository;
    private final CourseManagementService courseManagementService;
    private final TrainerPermissionService permissionService;
    private final AuditLogService auditLogService;
    @Autowired(required = false)
    private CacheInvalidationService cacheInvalidationService;

    public AdminService(UserRepository userRepository,
                        RoleRepository roleRepository,
                        PasswordEncoder passwordEncoder,
                        CourseRepository courseRepository,
                        CourseProgressRepository progressRepository,
                        CourseTrainerAssignmentRepository assignmentRepository,
                        TrainerPermissionRepository permissionRepository,
                        TrainerInvitationRepository invitationRepository,
                        CompanyRepository companyRepository,
                        JobCategoryRepository jobCategoryRepository,
                        CourseCategoryRepository courseCategoryRepository,
                        JobPostingRepository jobPostingRepository,
                        JobApplicationRepository jobApplicationRepository,
                        PaymentOrderRepository paymentOrderRepository,
                        AnnouncementRepository announcementRepository,
                        NotificationRepository notificationRepository,
                        SecurityAuditEventRepository auditEventRepository,
                        PlatformSettingRepository settingRepository,
                        CourseManagementService courseManagementService,
                        TrainerPermissionService permissionService,
                        AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.courseRepository = courseRepository;
        this.progressRepository = progressRepository;
        this.assignmentRepository = assignmentRepository;
        this.permissionRepository = permissionRepository;
        this.invitationRepository = invitationRepository;
        this.companyRepository = companyRepository;
        this.jobCategoryRepository = jobCategoryRepository;
        this.courseCategoryRepository = courseCategoryRepository;
        this.jobPostingRepository = jobPostingRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.paymentOrderRepository = paymentOrderRepository;
        this.announcementRepository = announcementRepository;
        this.notificationRepository = notificationRepository;
        this.auditEventRepository = auditEventRepository;
        this.settingRepository = settingRepository;
        this.courseManagementService = courseManagementService;
        this.permissionService = permissionService;
        this.auditLogService = auditLogService;
    }

    // -------------------------------------------------------------------------
    // Dashboard & Analytics
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> dashboard() {
        List<User> allUsers = userRepository.findAll();
        long students = 0, trainers = 0, admins = 0, activeUsers = 0, suspendedUsers = 0, deactivatedUsers = 0;
        for (User u : allUsers) {
            String role = roleName(u);
            if ("STUDENT".equals(role)) students++;
            else if ("TRAINER".equals(role)) trainers++;
            else if (ADMIN_ROLES.contains(role)) admins++;

            String status = accountStatus(u);
            if ("ACTIVE".equals(status)) activeUsers++;
            else if ("SUSPENDED".equals(status)) suspendedUsers++;
            else if ("DEACTIVATED".equals(status)) deactivatedUsers++;
        }

        List<Course> allCourses = courseRepository.findAllByOrderByIdAsc();
        long publishedCourses = 0, draftCourses = 0, archivedCourses = 0, pendingApproval = 0, rejectedCourses = 0;
        for (Course c : allCourses) {
            if (Boolean.TRUE.equals(c.getArchived())) archivedCourses++;
            else if (Boolean.TRUE.equals(c.getPublished())) publishedCourses++;
            else draftCourses++;

            String approval = c.getApprovalStatus() == null ? "APPROVED" : c.getApprovalStatus().toUpperCase(Locale.ROOT);
            if ("PENDING_REVIEW".equals(approval)) pendingApproval++;
            else if ("REJECTED".equals(approval)) rejectedCourses++;
        }

        Long revenuePaise = paymentOrderRepository.sumCapturedRevenuePaise();
        long totalRevenueInr = (revenuePaise == null ? 0L : revenuePaise) / 100L;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalStudents", students);
        out.put("totalTrainers", trainers);
        out.put("totalAdmins", admins);
        out.put("activeUsers", activeUsers);
        out.put("suspendedUsers", suspendedUsers);
        out.put("deactivatedUsers", deactivatedUsers);
        out.put("totalCourses", allCourses.size());
        out.put("publishedCourses", publishedCourses);
        out.put("draftCourses", draftCourses);
        out.put("archivedCourses", archivedCourses);
        out.put("pendingCourseApprovals", pendingApproval);
        out.put("rejectedCourses", rejectedCourses);
        out.put("totalEnrollments", progressRepository.count());
        out.put("uniqueEnrolledStudents", progressRepository.countDistinctStudents());
        out.put("capturedRevenuePaise", revenuePaise == null ? 0L : revenuePaise);
        out.put("capturedRevenueInr", totalRevenueInr);
        out.put("totalJobs", jobPostingRepository.count());
        out.put("publishedJobs", jobPostingRepository.countByStatus(JobStatus.PUBLISHED));
        out.put("draftJobs", jobPostingRepository.countByStatus(JobStatus.DRAFT));
        out.put("totalJobApplications", jobApplicationRepository.count());
        out.put("totalCompanies", companyRepository.count());
        out.put("totalCourseCategories", courseCategoryRepository.count());
        out.put("totalJobCategories", jobCategoryRepository.count());
        LocalDateTime now = LocalDateTime.now();
        out.put("pendingInvitations", invitationRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(i -> "PENDING".equalsIgnoreCase(i.getStatus())
                        && (i.getExpiresAt() == null || !i.getExpiresAt().isBefore(now)))
                .count());
        out.put("recentAuditLogs", auditEventRepository.findTop15ByOrderByCreatedAtDesc().stream()
                .map(this::auditView).toList());
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> analytics() {
        List<Course> courses = courseRepository.findAllByOrderByIdAsc();
        Map<String, Long> coursesByCategory = new LinkedHashMap<>();
        Map<String, Long> enrollmentsByCourse = new LinkedHashMap<>();
        List<Map<String, Object>> topCourses = new ArrayList<>();

        for (Course c : courses) {
            String cat = c.getCategory() == null || c.getCategory().isBlank() ? "Uncategorized" : c.getCategory();
            coursesByCategory.merge(cat, 1L, Long::sum);
            long enrolled = progressRepository.countByCourse(c);
            enrollmentsByCourse.put(c.getTitle(), enrolled);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("slug", c.getSlug());
            row.put("title", c.getTitle());
            row.put("category", cat);
            row.put("enrolledStudents", enrolled);
            row.put("published", Boolean.TRUE.equals(c.getPublished()));
            row.put("archived", Boolean.TRUE.equals(c.getArchived()));
            row.put("courseType", c.getCourseType() == null ? "FREE" : c.getCourseType());
            row.put("price", c.getPrice() == null ? BigDecimal.ZERO : c.getPrice());
            topCourses.add(row);
        }
        topCourses.sort((a, b) -> Long.compare((Long) b.get("enrolledStudents"), (Long) a.get("enrolledStudents")));
        if (topCourses.size() > 10) {
            topCourses = topCourses.subList(0, 10);
        }

        List<User> allUsers = userRepository.findAll();
        Map<String, Long> usersByRole = new LinkedHashMap<>();
        Map<String, Long> usersByStatus = new LinkedHashMap<>();
        for (User u : allUsers) {
            usersByRole.merge(roleName(u), 1L, Long::sum);
            usersByStatus.merge(accountStatus(u), 1L, Long::sum);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("overview", dashboard());
        out.put("usersByRole", usersByRole);
        out.put("usersByStatus", usersByStatus);
        out.put("coursesByCategory", coursesByCategory);
        out.put("topCourses", topCourses);
        out.put("jobAnalytics", jobAnalytics());
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> jobAnalytics() {
        List<JobPosting> jobs = jobPostingRepository.findAll();
        Map<String, Long> byStatus = new LinkedHashMap<>();
        Map<String, Long> byEmploymentType = new LinkedHashMap<>();
        Map<String, Long> byWorkArrangement = new LinkedHashMap<>();
        Map<String, Long> byCompany = new LinkedHashMap<>();

        for (JobPosting j : jobs) {
            String status = j.getStatus() == null ? "UNKNOWN" : j.getStatus().name();
            byStatus.merge(status, 1L, Long::sum);
            String emp = j.getEmploymentType() == null ? "UNSPECIFIED" : j.getEmploymentType().name();
            byEmploymentType.merge(emp, 1L, Long::sum);
            String arr = j.getWorkArrangement() == null ? "UNSPECIFIED" : j.getWorkArrangement().name();
            byWorkArrangement.merge(arr, 1L, Long::sum);
            String company = j.getCompanyName() == null || j.getCompanyName().isBlank() ? "Unknown" : j.getCompanyName();
            byCompany.merge(company, 1L, Long::sum);
        }

        List<JobApplication> apps = jobApplicationRepository.findAll();
        Map<String, Long> applicationsByStatus = new LinkedHashMap<>();
        for (JobApplication a : apps) {
            String st = a.getStatus() == null ? "UNKNOWN" : a.getStatus().name();
            applicationsByStatus.merge(st, 1L, Long::sum);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalJobs", jobs.size());
        out.put("totalApplications", apps.size());
        out.put("jobsByStatus", byStatus);
        out.put("jobsByEmploymentType", byEmploymentType);
        out.put("jobsByWorkArrangement", byWorkArrangement);
        out.put("jobsByCompany", byCompany);
        out.put("applicationsByStatus", applicationsByStatus);
        return out;
    }

    // -------------------------------------------------------------------------
    // Students CRUD & Status
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> listStudents(String status, String q, int page, int size) {
        return listUsersByRoles(STUDENT_ROLES, status, q, page, size, false);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getStudent(Long id) {
        User user = requireUserWithRole(id, STUDENT_ROLES, "Student");
        return userDetailView(user, false);
    }

    @Transactional
    public Map<String, Object> createStudent(Map<String, Object> body, String actor) {
        User user = createUserWithRole(body, "STUDENT");
        auditLogService.record("ADMIN_STUDENT_CREATED", actor, user.getUsername(), "email=" + user.getEmail());
        return userDetailView(user, false);
    }

    @Transactional
    public Map<String, Object> updateStudent(Long id, Map<String, Object> body, String actor) {
        User user = requireUserWithRole(id, STUDENT_ROLES, "Student");
        applyUserUpdate(user, body, actor);
        userRepository.save(user);
        auditLogService.record("ADMIN_STUDENT_UPDATED", actor, user.getUsername(), "status=" + accountStatus(user));
        return userDetailView(user, false);
    }

    @Transactional
    public Map<String, Object> updateStudentStatus(Long id, String status, String actor) {
        User user = requireUserWithRole(id, STUDENT_ROLES, "Student");
        applyAccountStatus(user, status, actor);
        userRepository.save(user);
        auditLogService.record("ADMIN_STUDENT_STATUS_CHANGED", actor, user.getUsername(), "status=" + accountStatus(user));
        return userDetailView(user, false);
    }

    // -------------------------------------------------------------------------
    // Trainers CRUD, Status, Permissions, Course Assignments, Invitations
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> listTrainers(String status, String q, int page, int size) {
        return listUsersByRoles(TRAINER_ROLES, status, q, page, size, true);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getTrainer(Long id) {
        User user = requireUserWithRole(id, TRAINER_ROLES, "Trainer");
        return userDetailView(user, true);
    }

    @Transactional
    public Map<String, Object> createTrainer(Map<String, Object> body, String actor) {
        User user = createUserWithRole(body, "TRAINER");
        TrainerPermission perms = TrainerPermission.builder()
                .user(user)
                .canCreateCourses(true)
                .canPublishDirectly(true)
                .canManageJobs(false)
                .canManageAnnouncements(true)
                .canManageCohorts(true)
                .canExportStudents(true)
                .updatedBy(actor)
                .build();
        permissionRepository.save(perms);
        auditLogService.record("ADMIN_TRAINER_CREATED", actor, user.getUsername(), "email=" + user.getEmail());
        return userDetailView(user, true);
    }

    @Transactional
    public Map<String, Object> updateTrainer(Long id, Map<String, Object> body, String actor) {
        User user = requireUserWithRole(id, TRAINER_ROLES, "Trainer");
        applyUserUpdate(user, body, actor);
        userRepository.save(user);
        auditLogService.record("ADMIN_TRAINER_UPDATED", actor, user.getUsername(), "status=" + accountStatus(user));
        return userDetailView(user, true);
    }

    @Transactional
    public Map<String, Object> updateTrainerStatus(Long id, String status, String actor) {
        User user = requireUserWithRole(id, TRAINER_ROLES, "Trainer");
        applyAccountStatus(user, status, actor);
        userRepository.save(user);
        auditLogService.record("ADMIN_TRAINER_STATUS_CHANGED", actor, user.getUsername(), "status=" + accountStatus(user));
        return userDetailView(user, true);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getTrainerPermissions(Long trainerId) {
        User trainer = requireUserWithRole(trainerId, TRAINER_ROLES, "Trainer");
        return permissionService.toMap(permissionService.effectivePermissions(trainer));
    }

    @Transactional
    public Map<String, Object> updateTrainerPermissions(Long trainerId, Map<String, Object> body, String actor) {
        User trainer = requireUserWithRole(trainerId, TRAINER_ROLES, "Trainer");
        TrainerPermission perms = permissionRepository.findByUser(trainer).orElseGet(() -> TrainerPermission.builder()
                .user(trainer)
                .build());
        if (body.containsKey("canCreateCourses")) perms.setCanCreateCourses(boolVal(body.get("canCreateCourses"), perms.isCanCreateCourses()));
        if (body.containsKey("canPublishDirectly")) perms.setCanPublishDirectly(boolVal(body.get("canPublishDirectly"), perms.isCanPublishDirectly()));
        if (body.containsKey("canManageJobs")) perms.setCanManageJobs(boolVal(body.get("canManageJobs"), perms.isCanManageJobs()));
        if (body.containsKey("canManageAnnouncements")) perms.setCanManageAnnouncements(boolVal(body.get("canManageAnnouncements"), perms.isCanManageAnnouncements()));
        if (body.containsKey("canManageCohorts")) perms.setCanManageCohorts(boolVal(body.get("canManageCohorts"), perms.isCanManageCohorts()));
        if (body.containsKey("canExportStudents")) perms.setCanExportStudents(boolVal(body.get("canExportStudents"), perms.isCanExportStudents()));
        perms.setUpdatedBy(actor);
        permissionRepository.save(perms);
        auditLogService.record("ADMIN_TRAINER_PERMISSIONS_UPDATED", actor, trainer.getUsername(),
                "create=" + perms.isCanCreateCourses()
                        + ", publish=" + perms.isCanPublishDirectly()
                        + ", jobs=" + perms.isCanManageJobs()
                        + ", announcements=" + perms.isCanManageAnnouncements()
                        + ", cohorts=" + perms.isCanManageCohorts()
                        + ", export=" + perms.isCanExportStudents());
        return permissionService.toMap(perms);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getTrainerCourses(Long trainerId) {
        User trainer = requireUserWithRole(trainerId, TRAINER_ROLES, "Trainer");
        return courseManagementService.coursesManagedBy(trainer).stream()
                .map(courseManagementService::courseView)
                .toList();
    }

    @Transactional
    public Map<String, Object> assignTrainerToCourse(String slug, Long trainerId, String actor) {
        Course course = courseRepository.findBySlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
        User trainer = requireUserWithRole(trainerId, TRAINER_ROLES, "Trainer");
        if (!assignmentRepository.existsByCourseAndTrainer(course, trainer)) {
            assignmentRepository.save(CourseTrainerAssignment.builder()
                    .course(course)
                    .trainer(trainer)
                    .assignedBy(actor)
                    .build());
            auditLogService.record("ADMIN_TRAINER_ASSIGNED_COURSE", actor, slug, "trainer=" + trainer.getUsername());
        }
        return courseManagementService.courseView(course);
    }

    @Transactional
    public Map<String, Object> removeTrainerFromCourse(String slug, Long trainerId, String actor) {
        Course course = courseRepository.findBySlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
        User trainer = requireUserWithRole(trainerId, TRAINER_ROLES, "Trainer");
        assignmentRepository.findByCourseAndTrainer(course, trainer).ifPresent(cta -> {
            assignmentRepository.delete(cta);
            auditLogService.record("ADMIN_TRAINER_REMOVED_COURSE", actor, slug, "trainer=" + trainer.getUsername());
        });
        return courseManagementService.courseView(course);
    }

    @Transactional
    public List<Map<String, Object>> listTrainerInvitations() {
        List<TrainerInvitation> invitations = invitationRepository.findAllByOrderByCreatedAtDesc();
        LocalDateTime now = LocalDateTime.now();
        for (TrainerInvitation inv : invitations) {
            expireIfPastDue(inv, now);
        }
        return invitations.stream()
                .map(this::invitationView)
                .toList();
    }

    @Transactional
    public Map<String, Object> createTrainerInvitation(Map<String, Object> body, String actor) {
        String email = requireText(body, "email", "Email is required").toLowerCase(Locale.ROOT);
        if (!email.contains("@")) {
            throw new IllegalArgumentException("A valid email address is required");
        }
        LocalDateTime now = LocalDateTime.now();
        List<TrainerInvitation> existingPending = invitationRepository.findByEmailIgnoreCaseAndStatus(email, "PENDING");
        boolean hasActivePending = false;
        for (TrainerInvitation existing : existingPending) {
            if (!expireIfPastDue(existing, now)) {
                hasActivePending = true;
            }
        }
        if (hasActivePending) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A pending invitation already exists for this email");
        }
        int expiresInDays = 7;
        Object daysRaw = body.get("expiresInDays");
        if (daysRaw != null) {
            try {
                expiresInDays = Math.max(1, Math.min(30, Integer.parseInt(String.valueOf(daysRaw))));
            } catch (NumberFormatException ignored) {
                expiresInDays = 7;
            }
        }
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String tokenHash = sha256Hex(rawToken);

        TrainerInvitation invite = TrainerInvitation.builder()
                .email(email)
                .fullName(trimOrNull(str(body.get("fullName"))))
                .note(trimOrNull(str(body.get("note"))))
                .tokenHash(tokenHash)
                .status("PENDING")
                .invitedBy(actor)
                .expiresAt(now.plusDays(expiresInDays))
                .build();
        invitationRepository.save(invite);
        auditLogService.record("ADMIN_TRAINER_INVITED", actor, email, "inviteId=" + invite.getId());

        Map<String, Object> out = invitationView(invite);
        // Returned exactly once on creation so the admin can copy/share it securely.
        out.put("inviteToken", rawToken);
        return out;
    }

    @Transactional
    public Map<String, Object> revokeTrainerInvitation(Long id, String actor) {
        TrainerInvitation invite = invitationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found"));
        invite.setStatus("REVOKED");
        invitationRepository.save(invite);
        auditLogService.record("ADMIN_TRAINER_INVITE_REVOKED", actor, invite.getEmail(), "inviteId=" + id);
        return invitationView(invite);
    }

    @Transactional
    public Map<String, Object> validateTrainerInvitation(String rawToken) {
        TrainerInvitation invite = requireValidPendingInvitation(rawToken);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("valid", true);
        out.put("email", invite.getEmail());
        out.put("fullName", invite.getFullName());
        out.put("expiresAt", invite.getExpiresAt());
        return out;
    }

    @Transactional
    public Map<String, Object> acceptTrainerInvitation(Map<String, Object> body) {
        String rawToken = requireText(body, "token", "Invitation token is required");
        String username = requireText(body, "username", "Username is required");
        String password = requireText(body, "password", "Password is required");
        if (password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters long");
        }
        if (userRepository.existsByUsername(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
        }

        TrainerInvitation invite = requireValidPendingInvitation(rawToken);
        String email = invite.getEmail().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }

        Role trainerRole = roleRepository.findByName("TRAINER")
                .orElseThrow(() -> new IllegalStateException("Role not found: TRAINER"));
        String providedFullName = trimOrNull(str(body.get("fullName")));
        User trainer = User.builder()
                .username(username)
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .role(trainerRole)
                .fullName(providedFullName != null ? providedFullName : invite.getFullName())
                .phone(trimOrNull(str(body.get("phone"))))
                .headline(trimOrNull(str(body.get("headline"))))
                .accountStatus("ACTIVE")
                .tokenVersion(0)
                .build();
        userRepository.save(trainer);

        TrainerPermission perms = TrainerPermission.builder()
                .user(trainer)
                .canCreateCourses(true)
                .canPublishDirectly(false)
                .canManageJobs(false)
                .canManageAnnouncements(true)
                .canManageCohorts(true)
                .canExportStudents(true)
                .updatedBy(invite.getInvitedBy())
                .build();
        permissionRepository.save(perms);

        invite.setStatus("ACCEPTED");
        invite.setAcceptedAt(LocalDateTime.now());
        invitationRepository.save(invite);

        auditLogService.record("TRAINER_INVITE_ACCEPTED", username, email, "inviteId=" + invite.getId());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", trainer.getId());
        out.put("username", trainer.getUsername());
        out.put("email", trainer.getEmail());
        out.put("fullName", trainer.getFullName());
        out.put("role", "TRAINER");
        out.put("status", "ACTIVE");
        return out;
    }

    // -------------------------------------------------------------------------
    // Courses Admin & Approval Workflow
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> listCourses(String status, Integer page, Integer size, String actor) {
        return courseManagementService.listForActor(actor, status, page, size);
    }

    @Transactional
    public Map<String, Object> approveCourse(String slug, String note, boolean publish, String actor) {
        Course course = courseRepository.findBySlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
        if (Boolean.TRUE.equals(course.getArchived())) {
            throw new IllegalArgumentException("Restore the archived course before approving it");
        }
        course.setApprovalStatus("APPROVED");
        course.setReviewNote(trimOrNull(note));
        course.setReviewedBy(actor);
        course.setReviewedAt(LocalDateTime.now());
        if (publish) {
            course.setPublished(true);
        }
        courseRepository.save(course);
        invalidateCourseCache(slug);
        auditLogService.record("ADMIN_COURSE_APPROVED", actor, slug, "publish=" + publish);
        return courseManagementService.courseView(course);
    }

    @Transactional
    public Map<String, Object> rejectCourse(String slug, String note, String actor) {
        Course course = courseRepository.findBySlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
        course.setApprovalStatus("REJECTED");
        course.setReviewNote(trimOrNull(note));
        course.setReviewedBy(actor);
        course.setReviewedAt(LocalDateTime.now());
        course.setPublished(false);
        courseRepository.save(course);
        invalidateCourseCache(slug);
        auditLogService.record("ADMIN_COURSE_REJECTED", actor, slug, "note=" + trimOrNull(note));
        return courseManagementService.courseView(course);
    }

    @Transactional
    public Map<String, Object> updateCoursePricing(String slug, Map<String, Object> body, String actor) {
        Course course = courseRepository.findBySlug(slug)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
        String type = str(body.get("courseType"));
        String resolvedType = type == null || type.isBlank() ? (course.getCourseType() == null ? "FREE" : course.getCourseType())
                : type.trim().toUpperCase(Locale.ROOT);
        if (!"FREE".equals(resolvedType) && !"PAID".equals(resolvedType)) {
            throw new IllegalArgumentException("courseType must be FREE or PAID");
        }
        BigDecimal price = BigDecimal.ZERO;
        if ("PAID".equals(resolvedType)) {
            Object rawPrice = body.get("price");
            if (rawPrice == null) throw new IllegalArgumentException("A positive price is required for PAID courses");
            try {
                price = new BigDecimal(String.valueOf(rawPrice));
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid price value");
            }
            if (price.signum() <= 0) {
                throw new IllegalArgumentException("A positive price is required for PAID courses");
            }
        }
        String currency = trimOrNull(str(body.get("currency")));
        course.setCourseType(resolvedType);
        course.setPrice(price);
        course.setCurrency(currency == null ? "INR" : currency.toUpperCase(Locale.ROOT));
        if (body.containsKey("featuredPopular")) {
            course.setFeaturedPopular(boolVal(body.get("featuredPopular"), Boolean.TRUE.equals(course.getFeaturedPopular())));
        }
        courseRepository.save(course);
        invalidateCourseCache(slug);
        auditLogService.record("ADMIN_COURSE_PRICING_UPDATED", actor, slug,
                resolvedType + " " + course.getPrice() + " " + course.getCurrency());
        return courseManagementService.courseView(course);
    }

    private void invalidateCourseCache(String slug) {
        if (cacheInvalidationService != null) {
            cacheInvalidationService.invalidateCourse(slug);
        }
    }

    // -------------------------------------------------------------------------
    // Course Categories & Job Categories
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<CourseCategory> listCourseCategories() {
        return courseCategoryRepository.findAllByOrderByDisplayOrderAscNameAsc();
    }

    @Transactional
    public CourseCategory createCourseCategory(Map<String, Object> body, String actor) {
        String name = requireText(body, "name", "Category name is required");
        String slug = slugify(str(body.get("slug")), name);
        if (courseCategoryRepository.existsBySlug(slug)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Course category slug already exists");
        }
        CourseCategory cat = CourseCategory.builder()
                .name(name)
                .slug(slug)
                .description(trimOrNull(str(body.get("description"))))
                .displayOrder(intVal(body.get("displayOrder"), 0))
                .active(boolVal(body.get("active"), true))
                .build();
        CourseCategory saved = courseCategoryRepository.save(cat);
        auditLogService.record("ADMIN_COURSE_CATEGORY_CREATED", actor, slug, name);
        return saved;
    }

    @Transactional
    public CourseCategory updateCourseCategory(Long id, Map<String, Object> body, String actor) {
        CourseCategory cat = courseCategoryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course category not found"));
        String name = trimOrNull(str(body.get("name")));
        if (name != null) cat.setName(name);
        if (body.containsKey("description")) cat.setDescription(trimOrNull(str(body.get("description"))));
        if (body.containsKey("displayOrder")) cat.setDisplayOrder(intVal(body.get("displayOrder"), cat.getDisplayOrder()));
        if (body.containsKey("active")) cat.setActive(boolVal(body.get("active"), cat.isActive()));
        CourseCategory saved = courseCategoryRepository.save(cat);
        auditLogService.record("ADMIN_COURSE_CATEGORY_UPDATED", actor, saved.getSlug(), saved.getName());
        return saved;
    }

    @Transactional
    public void deleteCourseCategory(Long id, String actor) {
        CourseCategory cat = courseCategoryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course category not found"));
        courseCategoryRepository.delete(cat);
        auditLogService.record("ADMIN_COURSE_CATEGORY_DELETED", actor, cat.getSlug(), cat.getName());
    }

    @Transactional(readOnly = true)
    public List<JobCategory> listJobCategories() {
        return jobCategoryRepository.findAllByOrderByNameAsc();
    }

    @Transactional
    public JobCategory createJobCategory(Map<String, Object> body, String actor) {
        String name = requireText(body, "name", "Category name is required");
        String slug = slugify(str(body.get("slug")), name);
        if (jobCategoryRepository.existsBySlug(slug)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Job category slug already exists");
        }
        JobCategory cat = JobCategory.builder()
                .name(name)
                .slug(slug)
                .description(trimOrNull(str(body.get("description"))))
                .active(boolVal(body.get("active"), true))
                .build();
        JobCategory saved = jobCategoryRepository.save(cat);
        auditLogService.record("ADMIN_JOB_CATEGORY_CREATED", actor, slug, name);
        return saved;
    }

    @Transactional
    public JobCategory updateJobCategory(Long id, Map<String, Object> body, String actor) {
        JobCategory cat = jobCategoryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job category not found"));
        String name = trimOrNull(str(body.get("name")));
        if (name != null) cat.setName(name);
        if (body.containsKey("description")) cat.setDescription(trimOrNull(str(body.get("description"))));
        if (body.containsKey("active")) cat.setActive(boolVal(body.get("active"), cat.isActive()));
        JobCategory saved = jobCategoryRepository.save(cat);
        auditLogService.record("ADMIN_JOB_CATEGORY_UPDATED", actor, saved.getSlug(), saved.getName());
        return saved;
    }

    @Transactional
    public void deleteJobCategory(Long id, String actor) {
        JobCategory cat = jobCategoryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job category not found"));
        jobCategoryRepository.delete(cat);
        auditLogService.record("ADMIN_JOB_CATEGORY_DELETED", actor, cat.getSlug(), cat.getName());
    }

    // -------------------------------------------------------------------------
    // Companies CRUD
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<Company> listCompanies() {
        return companyRepository.findAllByOrderByNameAsc();
    }

    @Transactional
    public Company createCompany(Map<String, Object> body, String actor) {
        String name = requireText(body, "name", "Company name is required");
        String slug = slugify(str(body.get("slug")), name);
        if (companyRepository.existsBySlug(slug)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Company slug already exists");
        }
        Company company = Company.builder()
                .name(name)
                .slug(slug)
                .website(VideoUrlValidator.validateOptionalHttpUrl(str(body.get("website")), "Website URL"))
                .logoUrl(VideoUrlValidator.validateOptionalHttpUrl(str(body.get("logoUrl")), "Logo URL"))
                .industry(trimOrNull(str(body.get("industry"))))
                .location(trimOrNull(str(body.get("location"))))
                .description(trimOrNull(str(body.get("description"))))
                .verified(boolVal(body.get("verified"), false))
                .active(boolVal(body.get("active"), true))
                .build();
        Company saved = companyRepository.save(company);
        auditLogService.record("ADMIN_COMPANY_CREATED", actor, slug, name);
        return saved;
    }

    @Transactional
    public Company updateCompany(Long id, Map<String, Object> body, String actor) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Company not found"));
        String name = trimOrNull(str(body.get("name")));
        if (name != null) company.setName(name);
        if (body.containsKey("website")) {
            company.setWebsite(VideoUrlValidator.validateOptionalHttpUrl(str(body.get("website")), "Website URL"));
        }
        if (body.containsKey("logoUrl")) {
            company.setLogoUrl(VideoUrlValidator.validateOptionalHttpUrl(str(body.get("logoUrl")), "Logo URL"));
        }
        if (body.containsKey("industry")) company.setIndustry(trimOrNull(str(body.get("industry"))));
        if (body.containsKey("location")) company.setLocation(trimOrNull(str(body.get("location"))));
        if (body.containsKey("description")) company.setDescription(trimOrNull(str(body.get("description"))));
        if (body.containsKey("verified")) company.setVerified(boolVal(body.get("verified"), company.isVerified()));
        if (body.containsKey("active")) company.setActive(boolVal(body.get("active"), company.isActive()));
        Company saved = companyRepository.save(company);
        auditLogService.record("ADMIN_COMPANY_UPDATED", actor, saved.getSlug(), saved.getName());
        return saved;
    }

    @Transactional
    public void deleteCompany(Long id, String actor) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Company not found"));
        companyRepository.delete(company);
        auditLogService.record("ADMIN_COMPANY_DELETED", actor, company.getSlug(), company.getName());
    }

    // -------------------------------------------------------------------------
    // Announcements & Notification Broadcast
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<Announcement> listAnnouncements() {
        return announcementRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public Announcement createAnnouncement(Map<String, Object> body, String actor) {
        String title = requireText(body, "title", "Title is required");
        String text = requireText(body, "body", "Body is required");
        String audience = normalizeAudience(str(body.get("audience")));
        Announcement announcement = Announcement.builder()
                .title(title)
                .body(text)
                .audience(audience)
                .author(actor)
                .courseSlug(trimOrNull(str(body.get("courseSlug"))))
                .build();
        Announcement saved = announcementRepository.save(announcement);
        auditLogService.record("ADMIN_ANNOUNCEMENT_CREATED", actor, String.valueOf(saved.getId()),
                "audience=" + audience + ", title=" + title);
        return saved;
    }

    @Transactional
    public Announcement updateAnnouncement(Long id, Map<String, Object> body, String actor) {
        Announcement a = announcementRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Announcement not found"));
        String title = trimOrNull(str(body.get("title")));
        if (title != null) a.setTitle(title);
        String text = trimOrNull(str(body.get("body")));
        if (text != null) a.setBody(text);
        if (body.containsKey("audience")) a.setAudience(normalizeAudience(str(body.get("audience"))));
        if (body.containsKey("courseSlug")) a.setCourseSlug(trimOrNull(str(body.get("courseSlug"))));
        Announcement saved = announcementRepository.save(a);
        auditLogService.record("ADMIN_ANNOUNCEMENT_UPDATED", actor, String.valueOf(id), saved.getTitle());
        return saved;
    }

    @Transactional
    public void deleteAnnouncement(Long id, String actor) {
        Announcement a = announcementRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Announcement not found"));
        announcementRepository.delete(a);
        auditLogService.record("ADMIN_ANNOUNCEMENT_DELETED", actor, String.valueOf(id), a.getTitle());
    }

    @Transactional
    public Map<String, Object> broadcastNotification(Map<String, Object> body, String actor) {
        String title = requireText(body, "title", "Title is required");
        String text = requireText(body, "body", "Message body is required");
        String audience = normalizeAudience(str(body.get("audience")));
        String category = trimOrNull(str(body.get("category")));
        String resolvedCategory = category == null ? "ANNOUNCEMENT" : category.toUpperCase(Locale.ROOT);
        if (resolvedCategory.length() > 24) resolvedCategory = resolvedCategory.substring(0, 24);
        String link = validateSafeLink(str(body.get("link")));

        List<User> recipients = switch (audience) {
            case "STUDENT" -> userRepository.findByRole_NameIn(STUDENT_ROLES);
            case "TRAINER" -> userRepository.findByRole_NameIn(TRAINER_ROLES);
            case "ADMIN" -> userRepository.findByRole_NameIn(ADMIN_ROLES);
            default -> userRepository.findAll();
        };

        int sent = 0;
        for (User recipient : recipients) {
            if (!"ACTIVE".equals(accountStatus(recipient))) continue;
            notificationRepository.save(Notification.builder()
                    .recipient(recipient)
                    .category(resolvedCategory)
                    .title(title)
                    .body(text)
                    .link(link)
                    .read(false)
                    .build());
            sent++;
        }
        auditLogService.record("ADMIN_NOTIFICATION_BROADCAST", actor, audience, "sent=" + sent + ", title=" + title);
        return Map.of("audience", audience, "recipientsNotified", sent);
    }

    // -------------------------------------------------------------------------
    // Audit Logs
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Map<String, Object> listAuditLogs(String action, String q, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(safePage, safeSize);
        Page<SecurityAuditEvent> result = auditEventRepository.search(
                action == null ? "" : action.trim(),
                q == null ? "" : q.trim(),
                pageable);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", result.getContent().stream().map(this::auditView).toList());
        out.put("page", result.getNumber());
        out.put("size", result.getSize());
        out.put("total", result.getTotalElements());
        out.put("totalPages", result.getTotalPages());
        return out;
    }

    // -------------------------------------------------------------------------
    // Platform Settings
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<PlatformSetting> listSettings() {
        return settingRepository.findAllByOrderByCategoryAscSettingKeyAsc();
    }

    @Transactional
    public PlatformSetting saveSetting(Map<String, Object> body, String actor) {
        String key = requireText(body, "settingKey", "settingKey is required");
        String lower = key.toLowerCase(Locale.ROOT);
        if (lower.contains("secret") || lower.contains("password") || lower.contains("api_key") || lower.contains("token")) {
            throw new IllegalArgumentException("Sensitive credentials must be configured via environment variables, not platform settings");
        }
        PlatformSetting setting = settingRepository.findBySettingKey(key).orElseGet(() -> PlatformSetting.builder()
                .settingKey(key)
                .build());
        setting.setSettingValue(str(body.get("settingValue")));
        String category = trimOrNull(str(body.get("category")));
        if (category != null) setting.setCategory(category.toUpperCase(Locale.ROOT));
        if (body.containsKey("description")) setting.setDescription(trimOrNull(str(body.get("description"))));
        setting.setUpdatedBy(actor);
        PlatformSetting saved = settingRepository.save(setting);
        auditLogService.record("ADMIN_SETTING_UPDATED", actor, key, "category=" + saved.getCategory());
        return saved;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Map<String, Object> listUsersByRoles(List<String> roles, String status, String q,
                                                 int page, int size, boolean includeTrainerDetails) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(safePage, safeSize);
        Page<User> result = userRepository.searchByRoles(
                roles,
                status == null || "ALL".equalsIgnoreCase(status.trim()) ? "" : status.trim(),
                q == null ? "" : q.trim(),
                pageable);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", result.getContent().stream().map(u -> userDetailView(u, includeTrainerDetails)).toList());
        out.put("page", result.getNumber());
        out.put("size", result.getSize());
        out.put("total", result.getTotalElements());
        out.put("totalPages", result.getTotalPages());
        return out;
    }

    private User requireUserWithRole(Long id, List<String> allowedRoles, String label) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, label + " not found"));
        if (!allowedRoles.contains(roleName(user))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, label + " not found");
        }
        return user;
    }

    private User createUserWithRole(Map<String, Object> body, String roleName) {
        String username = requireText(body, "username", "Username is required");
        String email = requireText(body, "email", "Email is required").toLowerCase(Locale.ROOT);
        String password = requireText(body, "password", "Password is required");
        if (password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters long");
        }
        if (userRepository.existsByUsername(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
        }
        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already exists");
        }
        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException("Role not found: " + roleName));
        User user = User.builder()
                .username(username)
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .role(role)
                .fullName(trimOrNull(str(body.get("fullName"))))
                .phone(trimOrNull(str(body.get("phone"))))
                .headline(trimOrNull(str(body.get("headline"))))
                .accountStatus("ACTIVE")
                .tokenVersion(0)
                .build();
        return userRepository.save(user);
    }

    private void applyUserUpdate(User user, Map<String, Object> body, String actor) {
        if (body.containsKey("fullName")) user.setFullName(trimOrNull(str(body.get("fullName"))));
        if (body.containsKey("phone")) user.setPhone(trimOrNull(str(body.get("phone"))));
        if (body.containsKey("headline")) user.setHeadline(trimOrNull(str(body.get("headline"))));
        if (body.containsKey("email")) {
            String email = trimOrNull(str(body.get("email")));
            if (email != null && !email.equalsIgnoreCase(user.getEmail())) {
                if (userRepository.existsByEmail(email)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already in use");
                }
                user.setEmail(email.toLowerCase(Locale.ROOT));
            }
        }
        if (body.containsKey("accountStatus")) {
            applyAccountStatus(user, str(body.get("accountStatus")), actor);
        }
    }

    private void applyAccountStatus(User user, String rawStatus, String actor) {
        String status = rawStatus == null ? "" : rawStatus.trim().toUpperCase(Locale.ROOT);
        if (!VALID_ACCOUNT_STATUSES.contains(status)) {
            throw new IllegalArgumentException("accountStatus must be ACTIVE, SUSPENDED or DEACTIVATED");
        }
        if (!"ACTIVE".equals(status) && actor != null && actor.equalsIgnoreCase(user.getUsername())) {
            throw new IllegalArgumentException("You cannot suspend or deactivate your own account");
        }
        String previous = accountStatus(user);
        user.setAccountStatus(status);
        if (!"ACTIVE".equals(status)) {
            if ("ACTIVE".equals(previous)) {
                // Immediately invalidate all existing JWTs for this account.
                user.setTokenVersion(user.getTokenVersion() + 1);
            }
            if (user.getEmail() != null && !user.getEmail().isBlank()) {
                List<TrainerInvitation> pending = invitationRepository.findByEmailIgnoreCaseAndStatus(user.getEmail(), "PENDING");
                for (TrainerInvitation inv : pending) {
                    inv.setStatus("REVOKED");
                    invitationRepository.save(inv);
                }
            }
        }
    }

    private boolean expireIfPastDue(TrainerInvitation inv, LocalDateTime now) {
        if ("PENDING".equalsIgnoreCase(inv.getStatus())
                && inv.getExpiresAt() != null
                && inv.getExpiresAt().isBefore(now)) {
            inv.setStatus("EXPIRED");
            invitationRepository.save(inv);
            return true;
        }
        return false;
    }

    private TrainerInvitation requireValidPendingInvitation(String rawToken) {
        String trimmed = trimOrNull(rawToken);
        if (trimmed == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invitation token is required");
        }
        String candidateHash = sha256Hex(trimmed);
        TrainerInvitation invite = invitationRepository.findByTokenHash(candidateHash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invalid or expired invitation token"));
        byte[] storedBytes = invite.getTokenHash() == null ? new byte[0] : invite.getTokenHash().getBytes(StandardCharsets.UTF_8);
        byte[] candidateBytes = candidateHash.getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(storedBytes, candidateBytes)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invalid or expired invitation token");
        }
        if (expireIfPastDue(invite, LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.GONE, "This invitation has expired");
        }
        if (!"PENDING".equalsIgnoreCase(invite.getStatus())) {
            throw new ResponseStatusException(HttpStatus.GONE, "This invitation is no longer valid");
        }
        return invite;
    }

    private Map<String, Object> userDetailView(User user, boolean includeTrainerDetails) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", user.getId());
        out.put("username", user.getUsername());
        out.put("email", user.getEmail());
        out.put("fullName", user.getFullName());
        out.put("phone", user.getPhone());
        out.put("headline", user.getHeadline());
        out.put("role", roleName(user));
        out.put("accountStatus", accountStatus(user));
        out.put("createdAt", user.getCreatedAt());
        out.put("updatedAt", user.getUpdatedAt());
        if (includeTrainerDetails) {
            out.put("permissions", permissionService.toMap(permissionService.effectivePermissions(user)));
            List<Course> managed = courseManagementService.coursesManagedBy(user);
            out.put("courseCount", managed.size());
            out.put("assignedCourseSlugs", managed.stream().map(Course::getSlug).toList());
        } else {
            out.put("enrolledCourses", progressRepository.findByUser(user).size());
        }
        return out;
    }

    private Map<String, Object> invitationView(TrainerInvitation inv) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", inv.getId());
        out.put("email", inv.getEmail());
        out.put("fullName", inv.getFullName());
        out.put("status", inv.getStatus());
        out.put("invitedBy", inv.getInvitedBy());
        out.put("note", inv.getNote());
        out.put("expiresAt", inv.getExpiresAt());
        out.put("acceptedAt", inv.getAcceptedAt());
        out.put("createdAt", inv.getCreatedAt());
        return out;
    }

    private Map<String, Object> auditView(SecurityAuditEvent e) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", e.getId());
        out.put("action", e.getAction());
        out.put("actor", e.getActor());
        out.put("target", e.getTarget());
        out.put("details", e.getDetails());
        out.put("createdAt", e.getCreatedAt());
        return out;
    }

    private static String roleName(User u) {
        return u == null || u.getRole() == null || u.getRole().getName() == null
                ? "" : u.getRole().getName().trim().toUpperCase(Locale.ROOT);
    }

    private static String accountStatus(User u) {
        return u == null || u.getAccountStatus() == null || u.getAccountStatus().isBlank()
                ? "ACTIVE" : u.getAccountStatus().trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizeAudience(String raw) {
        String val = raw == null || raw.isBlank() ? "ALL" : raw.trim().toUpperCase(Locale.ROOT);
        if (!VALID_AUDIENCES.contains(val)) {
            throw new IllegalArgumentException("Audience must be ALL, STUDENT, TRAINER or ADMIN");
        }
        return val;
    }

    private static String validateSafeLink(String raw) {
        String link = trimOrNull(raw);
        if (link == null) return null;
        if (link.startsWith("/") && !link.startsWith("//")) return link;
        return VideoUrlValidator.validateOptionalHttpUrl(link, "Notification link");
    }

    private static String slugify(String provided, String fallbackName) {
        String source = provided != null && !provided.isBlank() ? provided : fallbackName;
        String slug = source.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (slug.isBlank()) throw new IllegalArgumentException("Could not generate a valid slug");
        return slug;
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static String requireText(Map<String, Object> body, String key, String message) {
        String val = body == null ? null : trimOrNull(str(body.get(key)));
        if (val == null) throw new IllegalArgumentException(message);
        return val;
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static boolean boolVal(Object o, boolean defaultVal) {
        if (o == null) return defaultVal;
        if (o instanceof Boolean b) return b;
        String s = String.valueOf(o).trim().toLowerCase(Locale.ROOT);
        if ("true".equals(s) || "1".equals(s)) return true;
        if ("false".equals(s) || "0".equals(s)) return false;
        return defaultVal;
    }

    private static int intVal(Object o, int defaultVal) {
        if (o == null) return defaultVal;
        if (o instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(o).trim());
        } catch (NumberFormatException ex) {
            return defaultVal;
        }
    }
}
