package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.ProblemPerformanceResponse;
import com.srhcodeverse.backend.dto.RecentSubmissionResponse;
import com.srhcodeverse.backend.dto.TrainerDashboardResponse;
import com.srhcodeverse.backend.service.TrainerDashboardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/trainer")
@PreAuthorize("hasAnyRole('TRAINER','ADMIN','ORG_ADMIN','SUPER_ADMIN')")
public class TrainerDashboardController {

    private final TrainerDashboardService trainerDashboardService;

    public TrainerDashboardController(TrainerDashboardService trainerDashboardService) {
        this.trainerDashboardService = trainerDashboardService;
    }

    @GetMapping("/dashboard")
    public TrainerDashboardResponse getDashboard(Authentication authentication) {
        return trainerDashboardService.getDashboard(authentication.getName());
    }

    @GetMapping("/dashboard/overview")
    public Map<String, Object> getOverview(Authentication authentication) {
        return trainerDashboardService.getAssignedOverview(authentication.getName());
    }

    @GetMapping("/dashboard/recent-submissions")
    public List<RecentSubmissionResponse> getRecentSubmissions(Authentication authentication) {
        return trainerDashboardService.getRecentSubmissions(authentication.getName());
    }

    @GetMapping("/dashboard/problem-performance")
    public List<ProblemPerformanceResponse> getProblemPerformance(Authentication authentication) {
        return trainerDashboardService.getProblemPerformance(authentication.getName());
    }
}