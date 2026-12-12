package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.dto.StudentDtos;
import com.srhcodeverse.backend.jobs.entity.StudentCareerProfile;
import com.srhcodeverse.backend.jobs.repository.StudentCareerProfileRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

@Service
public class CareerProfileService {

    private final StudentCareerProfileRepository profileRepository;
    private final UserRepository userRepository;

    public CareerProfileService(StudentCareerProfileRepository profileRepository, UserRepository userRepository) {
        this.profileRepository = profileRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public StudentDtos.CareerProfileResponse get(String username) {
        User user = user(username);
        return profileRepository.findByUser(user).map(this::toResponse)
                .orElseGet(() -> new StudentDtos.CareerProfileResponse(null, null, null, null, null, null,
                        null, null, null, null, null, null, null, null, null, null, 0, null));
    }

    @Transactional
    public StudentDtos.CareerProfileResponse update(String username, StudentDtos.CareerProfileRequest request) {
        User user = user(username);
        StudentCareerProfile profile = profileRepository.findByUser(user).orElseGet(() ->
                StudentCareerProfile.builder().user(user).build());

        profile.setHeadline(clean(request.headline()));
        profile.setPhone(clean(request.phone()));
        profile.setEducationLevel(clean(request.educationLevel()));
        profile.setGraduationYear(request.graduationYear());
        profile.setBranch(clean(request.branch()));
        profile.setCgpa(request.cgpa());
        profile.setSkills(clean(request.skills()));
        profile.setProjects(clean(request.projects()));
        profile.setCertifications(clean(request.certifications()));
        profile.setInternshipExperience(clean(request.internshipExperience()));
        profile.setWorkExperience(clean(request.workExperience()));
        profile.setExperienceYears(request.experienceYears());
        profile.setPortfolioUrl(clean(request.portfolioUrl()));
        profile.setGithubUrl(clean(request.githubUrl()));
        profile.setLinkedinUrl(clean(request.linkedinUrl()));
        profile.setUpdatedAt(LocalDateTime.now());

        return toResponse(profileRepository.save(profile));
    }

    private StudentDtos.CareerProfileResponse toResponse(StudentCareerProfile p) {
        int completion = completion(p);
        return new StudentDtos.CareerProfileResponse(
                p.getId(), p.getHeadline(), p.getPhone(), p.getEducationLevel(), p.getGraduationYear(),
                p.getBranch(), p.getCgpa(), p.getSkills(), p.getProjects(), p.getCertifications(),
                p.getInternshipExperience(), p.getWorkExperience(), p.getExperienceYears(),
                p.getPortfolioUrl(), p.getGithubUrl(), p.getLinkedinUrl(), completion, p.getUpdatedAt());
    }

    private int completion(StudentCareerProfile p) {
        Object[] fields = {p.getHeadline(), p.getEducationLevel(), p.getGraduationYear(), p.getBranch(),
                p.getCgpa(), p.getSkills(), p.getProjects(), p.getCertifications(),
                p.getInternshipExperience(), p.getWorkExperience(), p.getPortfolioUrl(),
                p.getGithubUrl(), p.getLinkedinUrl()};
        int filled = 0;
        for (Object field : fields) {
            if (field != null && !field.toString().isBlank()) filled++;
        }
        return Math.round((filled * 100f) / fields.length);
    }

    private String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private User user(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }
}
