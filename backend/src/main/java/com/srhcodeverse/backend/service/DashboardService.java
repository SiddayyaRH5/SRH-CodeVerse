package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.config.CacheProperties;
import com.srhcodeverse.backend.dto.AchievementResponse;
import com.srhcodeverse.backend.dto.ActivityHeatmapResponse;
import com.srhcodeverse.backend.dto.DashboardResponse;
import com.srhcodeverse.backend.dto.DayCount;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.UserRepository;
import com.srhcodeverse.backend.repository.SubmissionRepository;
import com.srhcodeverse.backend.repository.StudentAchievementRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {

    private final UserRepository userRepository;
    private final SubmissionRepository submissionRepository;
    private final LeaderboardService leaderboardService;
    private final StudentAchievementRepository studentAchievementRepository;
    @Autowired(required = false)
    private HybridCacheService hybridCacheService;

    /** Blank keeps the previous JVM-default-zone behaviour. */
    @Value("${codeverse.analytics.timezone:}")
    private String configuredTimezone;

    private ZoneId zone() {
        return configuredTimezone == null || configuredTimezone.isBlank()
                ? ZoneId.systemDefault()
                : ZoneId.of(configuredTimezone);
    }

    public DashboardService(
            UserRepository userRepository,
            SubmissionRepository submissionRepository,
            LeaderboardService leaderboardService,
            StudentAchievementRepository studentAchievementRepository) {

        this.userRepository = userRepository;
        this.submissionRepository = submissionRepository;
        this.leaderboardService = leaderboardService;
        this.studentAchievementRepository = studentAchievementRepository;
    }

    public DashboardResponse getDashboard(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        if (hybridCacheService == null) {
            return loadStudentDashboard(user);
        }

        // User-isolated key: dashboard:student:{userId} — never shared across users.
        String key = CacheInvalidationService.studentDashboardKey(user.getId());
        return hybridCacheService.getOrLoad(
                CacheProperties.DASHBOARD_STUDENT,
                key,
                DashboardResponse.class,
                () -> loadStudentDashboard(user));
    }

    private DashboardResponse loadStudentDashboard(User user) {
        long solvedCount = submissionRepository.countDistinctSolvedProblems(user);

        return DashboardResponse.builder()
                .username(user.getUsername())
                .role(user.getRole().getName())
                .problemsSolved((int) solvedCount)
                .forgeStreakCurrent(user.getForgeStreakCurrent())
                .forgeStreakLongest(user.getForgeStreakLongest())
                .rank(leaderboardService.getRankForUser(user.getUsername()))
                .build();
    }

    public ActivityHeatmapResponse getActivityHeatmap(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        java.time.LocalDate startDate = java.time.LocalDate.now().minusDays(90);
        Map<LocalDate, Long> countsByDate = AnalyticsDates.countByDay(
                submissionRepository.findSubmissionTimesForStudentAfter(user, startDate.atStartOfDay()),
                zone());

        List<DayCount> days = new ArrayList<>();
        for (int i = 90; i >= 0; i--) {
            LocalDate date = java.time.LocalDate.now().minusDays(i);
            days.add(DayCount.builder()
                    .date(date.toString())
                    .count(countsByDate.getOrDefault(date, 0L))
                    .build());
        }

        return ActivityHeatmapResponse.builder().days(days).build();
    }

    public List<AchievementResponse> getAchievements(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        return studentAchievementRepository
                .findByStudentOrderByEarnedAtDesc(user)
                .stream()
                .map(sa -> AchievementResponse.builder()
                        .code(sa.getAchievement().getCode())
                        .name(sa.getAchievement().getName())
                        .description(sa.getAchievement().getDescription())
                        .icon(sa.getAchievement().getIcon())
                        .earnedAt(sa.getEarnedAt())
                        .build())
                .collect(Collectors.toList());
    }
}