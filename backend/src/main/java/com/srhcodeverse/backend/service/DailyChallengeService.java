package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.config.CacheProperties;
import com.srhcodeverse.backend.dto.DailyChallengeResponse;
import com.srhcodeverse.backend.dto.SetDailyChallengeRequest;
import com.srhcodeverse.backend.entity.DailyChallenge;
import com.srhcodeverse.backend.entity.Problem;
import com.srhcodeverse.backend.repository.DailyChallengeRepository;
import com.srhcodeverse.backend.repository.ProblemRepository;
import com.srhcodeverse.backend.repository.SubmissionRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class DailyChallengeService {

    private final DailyChallengeRepository dailyChallengeRepository;
    private final ProblemRepository problemRepository;
    private final UserRepository userRepository;
    private final SubmissionRepository submissionRepository;
    @Autowired(required = false)
    private HybridCacheService hybridCacheService;
    @Autowired(required = false)
    private CacheInvalidationService cacheInvalidationService;

    public DailyChallengeService(DailyChallengeRepository dailyChallengeRepository, ProblemRepository problemRepository,
                                  UserRepository userRepository, SubmissionRepository submissionRepository) {
        this.dailyChallengeRepository = dailyChallengeRepository;
        this.problemRepository = problemRepository;
        this.userRepository = userRepository;
        this.submissionRepository = submissionRepository;
    }

    public DailyChallengeResponse getTodaysChallenge(String username) {
        LocalDate today = LocalDate.now();
        DailyChallengeResponse base = hybridCacheService == null
                ? loadPublicTodaysChallenge(today)
                : hybridCacheService.getOrLoad(
                        CacheProperties.PUBLIC_DAILY_CHALLENGE,
                        today.toString(),
                        DailyChallengeResponse.class,
                        () -> loadPublicTodaysChallenge(today));

        if (base == null) {
            return null;
        }

        boolean solvedToday = username != null && submissionRepository
                .existsByStudent_UsernameAndProblem_IdAndStatusAndSubmittedAtAfter(
                        username, base.getProblemId(),
                        com.srhcodeverse.backend.entity.Submission.Status.PASSED,
                        today.atStartOfDay());

        return DailyChallengeResponse.builder()
                .problemId(base.getProblemId())
                .title(base.getTitle())
                .difficulty(base.getDifficulty())
                .topic(base.getTopic())
                .rewardPoints(base.getRewardPoints())
                .solvedToday(solvedToday)
                .build();
    }

    private DailyChallengeResponse loadPublicTodaysChallenge(LocalDate today) {
        DailyChallenge challenge = dailyChallengeRepository.findByChallengeDate(today)
                .orElse(null);

        if (challenge == null) {
            return null;
        }

        return DailyChallengeResponse.builder()
                .problemId(challenge.getProblem().getId())
                .title(challenge.getProblem().getTitle())
                .difficulty(challenge.getProblem().getDifficulty().name())
                .topic(challenge.getProblem().getTopic())
                .rewardPoints(challenge.getRewardPoints())
                .solvedToday(false)
                .build();
    }

    public void setTodaysChallenge(SetDailyChallengeRequest request) {
        Problem problem = problemRepository.findById(request.getProblemId())
                .orElseThrow(() -> new IllegalArgumentException("Problem not found"));

        LocalDate today = LocalDate.now();
        DailyChallenge challenge = dailyChallengeRepository.findByChallengeDate(today)
                .orElse(DailyChallenge.builder().challengeDate(today).build());

        challenge.setProblem(problem);
        challenge.setRewardPoints(request.getRewardPoints() != null ? request.getRewardPoints() : 10);

        dailyChallengeRepository.save(challenge);
        if (cacheInvalidationService != null) {
            cacheInvalidationService.invalidateDailyChallenge();
        }
    }
}