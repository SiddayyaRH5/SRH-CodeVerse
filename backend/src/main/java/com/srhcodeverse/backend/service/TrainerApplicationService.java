package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.dto.TrainerApplicationRequest;
import com.srhcodeverse.backend.dto.TrainerApplicationResponse;
import com.srhcodeverse.backend.entity.Role;
import com.srhcodeverse.backend.entity.TrainerApplication;
import com.srhcodeverse.backend.entity.TrainerApplicationStatus;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.RoleRepository;
import com.srhcodeverse.backend.repository.TrainerApplicationRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Trainer applications: public submission plus administrator-only review.
 *
 * Security invariants:
 * - Submitting an application creates no account and grants no role.
 * - Only an administrator can approve/reject (enforced by the controller's method security).
 * - Approval never overwrites an existing account or changes an existing user's role.
 */
@Service
public class TrainerApplicationService {

    private final TrainerApplicationRepository applications;
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;

    public TrainerApplicationService(TrainerApplicationRepository applications, UserRepository users,
                                     RoleRepository roles, PasswordEncoder passwordEncoder) {
        this.applications = applications;
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public TrainerApplicationResponse submit(TrainerApplicationRequest request) {
        String username = request.getUsername().trim();
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("Passwords do not match");
        }
        if (users.existsByUsername(username) || users.existsByEmail(email)) {
            throw new IllegalArgumentException("An account with this username or email already exists");
        }
        if (applications.existsByUsernameAndStatus(username, TrainerApplicationStatus.PENDING_APPROVAL)
                || applications.existsByEmailIgnoreCaseAndStatus(email, TrainerApplicationStatus.PENDING_APPROVAL)) {
            throw new IllegalArgumentException("A trainer application with this username or email is already pending");
        }

        TrainerApplication application = TrainerApplication.builder()
                .fullName(request.getFullName().trim())
                .username(username)
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .professionalHeadline(trimToNull(request.getProfessionalHeadline()))
                .biography(trimToNull(request.getBiography()))
                .areasOfExpertise(trimToNull(request.getAreasOfExpertise()))
                .teachingExperience(trimToNull(request.getTeachingExperience()))
                .qualifications(trimToNull(request.getQualifications()))
                .linkedinUrl(VideoUrlValidator.validateOptionalHttpUrl(trimToNull(request.getLinkedinUrl()), "LinkedIn URL"))
                .githubUrl(VideoUrlValidator.validateOptionalHttpUrl(trimToNull(request.getGithubUrl()), "GitHub URL"))
                .portfolioUrl(VideoUrlValidator.validateOptionalHttpUrl(trimToNull(request.getPortfolioUrl()), "Portfolio URL"))
                .status(TrainerApplicationStatus.PENDING_APPROVAL)
                .build();
        return toResponse(applications.save(application));
    }

    /** Public status lookup: requires the application id *and* the matching email. */
    @Transactional(readOnly = true)
    public TrainerApplicationResponse status(Long id, String email) {
        TrainerApplication application = applications.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Trainer application not found"));
        if (email == null || !application.getEmail().equalsIgnoreCase(email.trim())) {
            throw new IllegalArgumentException("Trainer application not found");
        }
        return toResponse(application);
    }

    @Transactional(readOnly = true)
    public List<TrainerApplicationResponse> list(String status) {
        List<TrainerApplication> found;
        if (status == null || status.isBlank()) {
            found = applications.findAllByOrderByCreatedAtDesc();
        } else {
            found = applications.findByStatusOrderByCreatedAtAsc(parseStatus(status));
        }
        return found.stream().map(this::toResponse).toList();
    }

    @Transactional
    public TrainerApplicationResponse approve(Long id, String adminUsername, String note) {
        TrainerApplication application = applications.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Trainer application not found"));
        if (application.getStatus() != TrainerApplicationStatus.PENDING_APPROVAL) {
            throw new IllegalArgumentException("Only pending applications can be approved");
        }
        // Never overwrite an existing account or change an existing user's role.
        if (users.existsByUsername(application.getUsername())
                || users.existsByEmail(application.getEmail())) {
            throw new IllegalArgumentException(
                    "An account with this username or email already exists; the application cannot be approved");
        }

        Role trainerRole = roles.findByName("TRAINER")
                .orElseThrow(() -> new IllegalStateException("TRAINER role not seeded"));
        User trainer = User.builder()
                .username(application.getUsername())
                .email(application.getEmail())
                .passwordHash(application.getPasswordHash())
                .role(trainerRole)
                .build();
        users.save(trainer);

        application.setStatus(TrainerApplicationStatus.APPROVED);
        application.setReviewedBy(adminUsername);
        application.setReviewedAt(LocalDateTime.now());
        application.setReviewNote(trimToNull(note));
        return toResponse(applications.save(application));
    }

    @Transactional
    public TrainerApplicationResponse reject(Long id, String adminUsername, String note) {
        TrainerApplication application = applications.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Trainer application not found"));
        if (application.getStatus() != TrainerApplicationStatus.PENDING_APPROVAL) {
            throw new IllegalArgumentException("Only pending applications can be rejected");
        }
        application.setStatus(TrainerApplicationStatus.REJECTED);
        application.setReviewedBy(adminUsername);
        application.setReviewedAt(LocalDateTime.now());
        application.setReviewNote(trimToNull(note));
        return toResponse(applications.save(application));
    }

    private TrainerApplicationStatus parseStatus(String status) {
        try {
            return TrainerApplicationStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Status must be PENDING_APPROVAL, APPROVED or REJECTED");
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private TrainerApplicationResponse toResponse(TrainerApplication application) {
        return TrainerApplicationResponse.builder()
                .id(application.getId())
                .fullName(application.getFullName())
                .username(application.getUsername())
                .email(application.getEmail())
                .professionalHeadline(application.getProfessionalHeadline())
                .areasOfExpertise(application.getAreasOfExpertise())
                .status(application.getStatus().name())
                .reviewNote(application.getReviewNote())
                .reviewedBy(application.getReviewedBy())
                .reviewedAt(application.getReviewedAt())
                .createdAt(application.getCreatedAt())
                .build();
    }
}
