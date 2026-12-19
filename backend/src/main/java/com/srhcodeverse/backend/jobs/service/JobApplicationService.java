package com.srhcodeverse.backend.jobs.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.dto.ApplicationDtos;
import com.srhcodeverse.backend.jobs.dto.JobDtos;
import com.srhcodeverse.backend.jobs.dto.StudentDtos;
import com.srhcodeverse.backend.jobs.entity.*;
import com.srhcodeverse.backend.jobs.repository.*;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.service.NotificationService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class JobApplicationService {

    private static final Set<String> ADMIN_ROLES = Set.of("SUPER_ADMIN", "ADMIN", "ORG_ADMIN");

    private static final Map<ApplicationStatus, Set<ApplicationStatus>> TRANSITIONS = buildTransitions();
    private static final Set<ApplicationStatus> WITHDRAWABLE = EnumSet.of(
            ApplicationStatus.APPLIED, ApplicationStatus.UNDER_REVIEW, ApplicationStatus.SHORTLISTED,
            ApplicationStatus.ASSESSMENT, ApplicationStatus.INTERVIEW_SCHEDULED);

    private final JobApplicationRepository applicationRepository;
    private final JobApplicationStatusHistoryRepository historyRepository;
    private final JobInterviewRepository interviewRepository;
    private final StudentResumeRepository resumeRepository;
    private final StudentCareerProfileRepository profileRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final JobPostingService jobPostingService;
    private final JobEligibilityService eligibilityService;
    private final ObjectMapper objectMapper;

    public JobApplicationService(JobApplicationRepository applicationRepository,
                                 JobApplicationStatusHistoryRepository historyRepository,
                                 JobInterviewRepository interviewRepository,
                                 StudentResumeRepository resumeRepository,
                                 StudentCareerProfileRepository profileRepository,
                                 UserRepository userRepository,
                                 NotificationService notificationService,
                                 JobPostingService jobPostingService,
                                 JobEligibilityService eligibilityService,
                                 ObjectMapper objectMapper) {
        this.applicationRepository = applicationRepository;
        this.historyRepository = historyRepository;
        this.interviewRepository = interviewRepository;
        this.resumeRepository = resumeRepository;
        this.profileRepository = profileRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.jobPostingService = jobPostingService;
        this.eligibilityService = eligibilityService;
        this.objectMapper = objectMapper;
    }

    // ---------------------------------------------------------------- student

    @Transactional
    public ApplicationDtos.ApplicationDetail apply(Long jobId, ApplicationDtos.ApplyRequest request, String username) {
        User student = student(username);
        JobPosting job = jobPostingService.requirePublished(jobId);
        LocalDateTime now = LocalDateTime.now();

        if (job.getApplicationOpenAt() != null && now.isBefore(job.getApplicationOpenAt())) {
            throw badRequest("Applications are not open yet");
        }
        if (job.getApplicationDeadline() != null && now.isAfter(job.getApplicationDeadline())) {
            throw badRequest("The application deadline has passed");
        }
        if (applicationRepository.existsByJobAndStudent(job, student)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already applied to this job");
        }
        if (job.getMaxApplications() != null && applicationRepository.countByJob(job) >= job.getMaxApplications()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This job is no longer accepting applications");
        }

        StudentCareerProfile profile = profileRepository.findByUser(student).orElse(null);
        JobDtos.EligibilityResponse eligibility = eligibilityService.evaluate(job, profile);
        if (!eligibilityService.isHardEligible(eligibility)) {
            String reasons = eligibility.checks().stream()
                    .filter(c -> JobEligibilityService.FAIL.equals(c.status()))
                    .map(JobDtos.EligibilityCheck::message)
                    .collect(Collectors.joining(" "));
            throw badRequest("You are not eligible for this job. " + reasons);
        }

        StudentResume resume = null;
        if (request.resumeId() != null) {
            resume = resumeRepository.findByIdAndStudent(request.resumeId(), student)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"));
        }
        if (job.isResumeRequired() && resume == null) {
            throw badRequest("A resume is required for this application");
        }
        if (job.isCoverLetterRequired() && isBlank(request.coverLetter())) {
            throw badRequest("A cover letter is required for this application");
        }
        validateAnswers(job, request.answers());

        JobApplication application = JobApplication.builder()
                .job(job)
                .student(student)
                .resume(resume)
                .resumeSnapshot(resume == null ? null
                        : (resume.getLabel() != null && !resume.getLabel().isBlank()
                        ? resume.getLabel() : resume.getOriginalFileName()))
                .coverLetter(trimToNull(request.coverLetter()))
                .answers(writeAnswers(request.answers()))
                .status(ApplicationStatus.APPLIED)
                .build();
        try {
            application = applicationRepository.saveAndFlush(application);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already applied to this job");
        }

        recordHistory(application, null, ApplicationStatus.APPLIED, student, "Application submitted");
        notifyStudent(student, "Application submitted",
                "Your application for " + job.getTitle() + " at " + job.getCompanyName() + " was submitted.",
                "/dashboard/career");
        notifyAdmins("New job application",
                student.getUsername() + " applied to " + job.getTitle() + ".",
                "/admin/jobs/" + job.getId() + "/applications");
        return toDetail(application, false);
    }

    @Transactional(readOnly = true)
    public List<ApplicationDtos.ApplicationSummary> myApplications(String username) {
        User student = student(username);
        return applicationRepository.findByStudentOrderByCreatedAtDesc(student).stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public ApplicationDtos.ApplicationDetail myApplication(Long applicationId, String username) {
        User student = student(username);
        JobApplication application = applicationRepository.findByIdAndStudent(applicationId, student)
                .orElseThrow(() -> notFound("Application not found"));
        return toDetail(application, false);
    }

    @Transactional
    public ApplicationDtos.ApplicationDetail withdraw(Long applicationId, String username, String note) {
        User student = student(username);
        JobApplication application = applicationRepository.findByIdAndStudent(applicationId, student)
                .orElseThrow(() -> notFound("Application not found"));
        if (!WITHDRAWABLE.contains(application.getStatus())) {
            throw badRequest("This application can no longer be withdrawn");
        }
        ApplicationStatus previous = application.getStatus();
        application.setStatus(ApplicationStatus.WITHDRAWN);
        applicationRepository.save(application);
        recordHistory(application, previous, ApplicationStatus.WITHDRAWN, student,
                isBlank(note) ? "Withdrawn by student" : note);
        notifyAdmins("Application withdrawn",
                student.getUsername() + " withdrew from " + application.getJob().getTitle() + ".",
                "/admin/jobs/" + application.getJob().getId() + "/applications");
        return toDetail(application, false);
    }

    @Transactional(readOnly = true)
    public StudentDtos.CareerDashboard dashboard(String username) {
        User student = student(username);
        return new StudentDtos.CareerDashboard(
                applicationRepository.countByStudent(student),
                applicationRepository.countByStudentAndStatus(student, ApplicationStatus.UNDER_REVIEW),
                applicationRepository.countByStudentAndStatus(student, ApplicationStatus.SHORTLISTED),
                applicationRepository.countByStudentAndStatus(student, ApplicationStatus.INTERVIEW_SCHEDULED),
                applicationRepository.countByStudentAndStatus(student, ApplicationStatus.SELECTED),
                applicationRepository.countByStudentAndStatus(student, ApplicationStatus.REJECTED),
                applicationRepository.findTop10ByStudentOrderByUpdatedAtDesc(student).stream()
                        .map(this::toSummary).toList());
    }

    // ------------------------------------------------------------------ admin

    @Transactional(readOnly = true)
    public JobDtos.PageResponse<ApplicationDtos.ApplicationSummary> adminList(Long jobId, String status,
                                                                              String q, int page, int size) {
        JobPosting job = jobPostingService.require(jobId);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        ApplicationStatus parsed = parseStatus(status);
        Page<JobApplication> result = (parsed == null && isBlank(q))
                ? applicationRepository.findByJob(job, pageable)
                : applicationRepository.searchByJob(job.getId(), parsed, normalize(q), pageable);
        return JobDtos.PageResponse.of(result.map(this::toSummary));
    }

    @Transactional(readOnly = true)
    public ApplicationDtos.ApplicationDetail adminDetail(Long jobId, Long applicationId, String adminUsername) {
        staff(adminUsername);
        JobPosting job = jobPostingService.require(jobId);
        JobApplication application = applicationRepository.findByIdAndJob(applicationId, job)
                .orElseThrow(() -> notFound("Application not found"));
        return toDetail(application, true);
    }

    @Transactional
    public ApplicationDtos.ApplicationDetail updateStatus(Long jobId, Long applicationId,
                                                          ApplicationDtos.StatusUpdateRequest request,
                                                          String adminUsername) {
        User admin = staff(adminUsername);
        JobPosting job = jobPostingService.require(jobId);
        JobApplication application = applicationRepository.findByIdAndJob(applicationId, job)
                .orElseThrow(() -> notFound("Application not found"));

        ApplicationStatus target = request.status();
        if (target == ApplicationStatus.WITHDRAWN) {
            throw badRequest("Only the student can withdraw an application");
        }
        if (target == application.getStatus()) {
            throw badRequest("Application is already in this status");
        }
        Set<ApplicationStatus> allowed = TRANSITIONS.getOrDefault(application.getStatus(), Set.of());
        if (!allowed.contains(target)) {
            throw badRequest("Invalid status transition from " + application.getStatus() + " to " + target);
        }

        ApplicationStatus previous = application.getStatus();
        application.setStatus(target);
        applicationRepository.save(application);
        recordHistory(application, previous, target, admin, request.publicNote());
        notifyStudent(application.getStudent(), "Application update",
                "Your application for " + application.getJob().getTitle() + " is now " + human(target) + ".",
                "/dashboard/career");
        return toDetail(application, true);
    }

    @Transactional
    public ApplicationDtos.ApplicationDetail updateNotes(Long jobId, Long applicationId,
                                                         ApplicationDtos.NotesRequest request, String adminUsername) {
        staff(adminUsername);
        JobPosting job = jobPostingService.require(jobId);
        JobApplication application = applicationRepository.findByIdAndJob(applicationId, job)
                .orElseThrow(() -> notFound("Application not found"));
        application.setRecruiterNotes(trimToNull(request.notes()));
        applicationRepository.save(application);
        return toDetail(application, true);
    }

    @Transactional
    public ApplicationDtos.ApplicationDetail scheduleInterview(Long jobId, Long applicationId,
                                                              ApplicationDtos.InterviewRequest request,
                                                              String adminUsername) {
        User admin = staff(adminUsername);
        JobPosting job = jobPostingService.require(jobId);
        JobApplication application = applicationRepository.findByIdAndJob(applicationId, job)
                .orElseThrow(() -> notFound("Application not found"));
        if (request.scheduledAt() == null) {
            throw badRequest("Interview date and time are required");
        }

        JobInterview interview = interviewRepository.findByApplication(application)
                .orElseGet(() -> JobInterview.builder().application(application).build());
        interview.setInterviewType(trimToNull(request.interviewType()));
        interview.setScheduledAt(request.scheduledAt());
        interview.setTimeZone(trimToNull(request.timeZone()));
        interview.setDurationMinutes(request.durationMinutes());
        interview.setMeetingUrl(trimToNull(request.meetingUrl()));
        interview.setLocation(trimToNull(request.location()));
        interview.setInstructions(trimToNull(request.instructions()));
        if (interview.getStatus() == null) interview.setStatus(InterviewStatus.SCHEDULED);
        interviewRepository.save(interview);

        if (application.getStatus() != ApplicationStatus.INTERVIEW_SCHEDULED
                && TRANSITIONS.getOrDefault(application.getStatus(), Set.of())
                        .contains(ApplicationStatus.INTERVIEW_SCHEDULED)) {
            ApplicationStatus previous = application.getStatus();
            application.setStatus(ApplicationStatus.INTERVIEW_SCHEDULED);
            applicationRepository.save(application);
            recordHistory(application, previous, ApplicationStatus.INTERVIEW_SCHEDULED, admin, "Interview scheduled");
        }

        notifyStudent(application.getStudent(), "Interview scheduled",
                "An interview for " + application.getJob().getTitle() + " is scheduled on "
                        + request.scheduledAt() + ".", "/dashboard/career");
        return toDetail(application, true);
    }

    @Transactional
    public ApplicationDtos.ApplicationDetail updateInterview(Long jobId, Long applicationId, Long interviewId,
                                                             ApplicationDtos.InterviewUpdateRequest request,
                                                             String adminUsername) {
        staff(adminUsername);
        JobPosting job = jobPostingService.require(jobId);
        JobApplication application = applicationRepository.findByIdAndJob(applicationId, job)
                .orElseThrow(() -> notFound("Application not found"));
        JobInterview interview = interviewRepository.findByIdAndApplication(interviewId, application)
                .orElseThrow(() -> notFound("Interview not found"));

        if (request.status() != null) interview.setStatus(request.status());
        if (request.feedback() != null) interview.setFeedback(trimToNull(request.feedback()));
        interviewRepository.save(interview);

        if (request.status() == InterviewStatus.CANCELLED) {
            notifyStudent(application.getStudent(), "Interview cancelled",
                    "The interview for " + application.getJob().getTitle() + " was cancelled.", "/dashboard/career");
        } else if (request.status() == InterviewStatus.RESCHEDULED) {
            notifyStudent(application.getStudent(), "Interview rescheduled",
                    "The interview for " + application.getJob().getTitle() + " was rescheduled.", "/dashboard/career");
        }
        return toDetail(application, true);
    }

    @Transactional(readOnly = true)
    public String exportCsv(Long jobId, String status, String adminUsername) {
        staff(adminUsername);
        JobPosting job = jobPostingService.require(jobId);
        List<JobApplication> applications = applicationRepository.exportByJob(job.getId(), parseStatus(status));
        StringBuilder csv = new StringBuilder();
        csv.append(CsvExporter.row(List.of("Application ID", "Student Username", "Student Email",
                "Job Title", "Company", "Status", "Applied At", "Last Updated",
                "Graduation Year", "Branch", "CGPA", "Skills"))).append("\r\n");
        for (JobApplication application : applications) {
            StudentCareerProfile profile = profileRepository.findByUser(application.getStudent()).orElse(null);
            csv.append(CsvExporter.row(Arrays.asList(
                    String.valueOf(application.getId()),
                    application.getStudent().getUsername(),
                    application.getStudent().getEmail(),
                    application.getJob().getTitle(),
                    application.getJob().getCompanyName(),
                    application.getStatus().name(),
                    String.valueOf(application.getCreatedAt()),
                    String.valueOf(application.getUpdatedAt()),
                    profile == null || profile.getGraduationYear() == null ? "" : String.valueOf(profile.getGraduationYear()),
                    profile == null ? "" : nullToEmpty(profile.getBranch()),
                    profile == null || profile.getCgpa() == null ? "" : profile.getCgpa().toPlainString(),
                    profile == null ? "" : nullToEmpty(profile.getSkills())
            ))).append("\r\n");
        }
        return csv.toString();
    }

    // ---------------------------------------------------------------- mapping

    private ApplicationDtos.ApplicationSummary toSummary(JobApplication application) {
        return new ApplicationDtos.ApplicationSummary(
                application.getId(), application.getJob().getId(), application.getJob().getTitle(),
                application.getJob().getCompanyName(), application.getStatus().name(),
                application.getCreatedAt(), application.getUpdatedAt());
    }

    private ApplicationDtos.ApplicationDetail toDetail(JobApplication application, boolean admin) {
        JobInterview interview = interviewRepository.findByApplication(application).orElse(null);
        List<ApplicationDtos.StatusHistoryResponse> history = historyRepository
                .findByApplicationOrderByCreatedAtAsc(application).stream()
                .map(h -> new ApplicationDtos.StatusHistoryResponse(
                        h.getPreviousStatus() == null ? null : h.getPreviousStatus().name(),
                        h.getNewStatus().name(),
                        h.getChangedBy() == null ? null : h.getChangedBy().getUsername(),
                        h.getPublicNote(), h.getCreatedAt()))
                .toList();
        String resumeLabel = application.getResume() == null
                ? application.getResumeSnapshot()
                : (application.getResume().getLabel() != null && !application.getResume().getLabel().isBlank()
                ? application.getResume().getLabel() : application.getResume().getOriginalFileName());
        return new ApplicationDtos.ApplicationDetail(
                application.getId(), application.getJob().getId(), application.getJob().getTitle(),
                application.getJob().getCompanyName(), application.getStudent().getUsername(),
                application.getStudent().getEmail(), application.getStatus().name(),
                application.getCreatedAt(), application.getUpdatedAt(), application.getCoverLetter(),
                readAnswers(application.getAnswers()),
                application.getResume() == null ? null : application.getResume().getId(),
                resumeLabel,
                interview == null ? null : toInterview(interview),
                history,
                admin ? application.getRecruiterNotes() : null,
                admin && interview != null ? interview.getFeedback() : null);
    }

    private ApplicationDtos.InterviewResponse toInterview(JobInterview interview) {
        return new ApplicationDtos.InterviewResponse(interview.getId(), interview.getInterviewType(),
                interview.getScheduledAt(), interview.getTimeZone(), interview.getDurationMinutes(),
                interview.getMeetingUrl(), interview.getLocation(), interview.getInstructions(),
                interview.getStatus() == null ? null : interview.getStatus().name());
    }

    // ---------------------------------------------------------------- helpers

    private void validateAnswers(JobPosting job, Map<String, String> answers) {
        List<String> questions = jobPostingService.toDetail(job).customQuestions();
        for (String question : questions) {
            String answer = answers == null ? null : answers.get(question);
            if (isBlank(answer)) {
                throw badRequest("Please answer: " + question);
            }
        }
    }

    private void recordHistory(JobApplication application, ApplicationStatus previous, ApplicationStatus next,
                               User actor, String note) {
        historyRepository.save(JobApplicationStatusHistory.builder()
                .application(application)
                .previousStatus(previous)
                .newStatus(next)
                .changedBy(actor)
                .publicNote(trimToNull(note))
                .build());
    }

    private void notifyStudent(User student, String title, String body, String link) {
        notificationService.notify(student, "CAREER", title, body, link);
    }

    private void notifyAdmins(String title, String body, String link) {
        userRepository.findByRole_NameIn(ADMIN_ROLES)
                .forEach(admin -> notificationService.notify(admin, "CAREER", title, body, link));
    }

    private User student(String username) {
        User user = user(username);
        if (!"STUDENT".equals(user.getRole().getName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Student account required");
        }
        return user;
    }

    private User staff(String username) {
        User user = user(username);
        if (!ADMIN_ROLES.contains(user.getRole().getName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized");
        }
        return user;
    }

    private User user(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }

    private String writeAnswers(Map<String, String> answers) {
        if (answers == null || answers.isEmpty()) return null;
        try {
            return objectMapper.writeValueAsString(answers);
        } catch (Exception ex) {
            throw badRequest("Invalid application answers");
        }
    }

    private Map<String, String> readAnswers(String raw) {
        if (raw == null || raw.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(raw, new TypeReference<Map<String, String>>() { });
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private static ApplicationStatus parseStatus(String value) {
        if (isBlank(value)) return null;
        try {
            return ApplicationStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static Map<ApplicationStatus, Set<ApplicationStatus>> buildTransitions() {
        Map<ApplicationStatus, Set<ApplicationStatus>> map = new EnumMap<>(ApplicationStatus.class);
        map.put(ApplicationStatus.APPLIED, EnumSet.of(ApplicationStatus.UNDER_REVIEW, ApplicationStatus.REJECTED));
        map.put(ApplicationStatus.UNDER_REVIEW, EnumSet.of(ApplicationStatus.SHORTLISTED, ApplicationStatus.REJECTED));
        map.put(ApplicationStatus.SHORTLISTED, EnumSet.of(ApplicationStatus.ASSESSMENT,
                ApplicationStatus.INTERVIEW_SCHEDULED, ApplicationStatus.REJECTED));
        map.put(ApplicationStatus.ASSESSMENT, EnumSet.of(ApplicationStatus.INTERVIEW_SCHEDULED,
                ApplicationStatus.REJECTED));
        map.put(ApplicationStatus.INTERVIEW_SCHEDULED, EnumSet.of(ApplicationStatus.SELECTED,
                ApplicationStatus.REJECTED));
        map.put(ApplicationStatus.SELECTED, EnumSet.noneOf(ApplicationStatus.class));
        map.put(ApplicationStatus.REJECTED, EnumSet.noneOf(ApplicationStatus.class));
        map.put(ApplicationStatus.WITHDRAWN, EnumSet.noneOf(ApplicationStatus.class));
        return Collections.unmodifiableMap(map);
    }

    private static String human(ApplicationStatus status) {
        return status.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
