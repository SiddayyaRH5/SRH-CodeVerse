package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.dto.JobDtos;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.SavedJob;
import com.srhcodeverse.backend.jobs.repository.SavedJobRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class SavedJobService {

    private final SavedJobRepository savedJobRepository;
    private final JobPostingService jobPostingService;
    private final UserRepository userRepository;

    public SavedJobService(SavedJobRepository savedJobRepository, JobPostingService jobPostingService,
                           UserRepository userRepository) {
        this.savedJobRepository = savedJobRepository;
        this.jobPostingService = jobPostingService;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<JobDtos.SavedJobResponse> list(String username) {
        User student = user(username);
        return savedJobRepository.findByStudentOrderByCreatedAtDesc(student).stream()
                .map(saved -> new JobDtos.SavedJobResponse(saved.getJob().getId(), saved.getJob().getTitle(),
                        saved.getJob().getCompanyName(), saved.getJob().getLocation(), saved.getCreatedAt()))
                .toList();
    }

    @Transactional
    public void save(String username, Long jobId) {
        User student = user(username);
        JobPosting job = jobPostingService.requirePublished(jobId);
        if (savedJobRepository.existsByStudentAndJob(student, job)) return;
        savedJobRepository.save(SavedJob.builder().student(student).job(job).build());
    }

    @Transactional
    public void remove(String username, Long jobId) {
        User student = user(username);
        JobPosting job = jobPostingService.require(jobId);
        savedJobRepository.findByStudentAndJob(student, job).ifPresent(savedJobRepository::delete);
    }

    private User user(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }
}
