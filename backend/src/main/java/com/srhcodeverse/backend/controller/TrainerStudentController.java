package com.srhcodeverse.backend.controller;

import com.srhcodeverse.backend.dto.ActivityHeatmapResponse;
import com.srhcodeverse.backend.dto.StudentDetailResponse;
import com.srhcodeverse.backend.dto.StudentSummaryResponse;
import com.srhcodeverse.backend.service.DashboardService;
import com.srhcodeverse.backend.service.TrainerStudentService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class TrainerStudentController {

    private final TrainerStudentService trainerStudentService;
    private final DashboardService dashboardService;

    public TrainerStudentController(TrainerStudentService trainerStudentService, DashboardService dashboardService) {
        this.trainerStudentService = trainerStudentService;
        this.dashboardService = dashboardService;
    }

    @PreAuthorize("hasAnyRole('TRAINER','ADMIN','ORG_ADMIN','SUPER_ADMIN')")
    @GetMapping("/api/trainer/students")
    public List<StudentSummaryResponse> getAllStudents(Authentication authentication) {
        return trainerStudentService.getStudentsForActor(authentication.getName());
    }

    @PreAuthorize("hasAnyRole('TRAINER','ADMIN','ORG_ADMIN','SUPER_ADMIN')")
    @GetMapping("/api/trainer/students/{username}")
    public StudentDetailResponse getStudentDetail(@PathVariable String username, Authentication authentication) {
        return trainerStudentService.getStudentDetailForActor(username, authentication.getName());
    }

    @PreAuthorize("hasAnyRole('TRAINER','ADMIN','ORG_ADMIN','SUPER_ADMIN')")
    @GetMapping("/api/trainer/students/{username}/activity")
    public ActivityHeatmapResponse getStudentActivity(@PathVariable String username, Authentication authentication) {
        trainerStudentService.assertCanViewStudent(username, authentication.getName());
        return dashboardService.getActivityHeatmap(username);
    }
}