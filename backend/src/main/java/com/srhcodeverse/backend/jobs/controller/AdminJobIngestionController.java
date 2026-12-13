package com.srhcodeverse.backend.jobs.controller;

import com.srhcodeverse.backend.jobs.service.JobExpiryService;
import com.srhcodeverse.backend.jobs.service.JobIngestionService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Administrative controls for automated job discovery. */
@RestController
@RequestMapping("/api/admin/jobs/ingestion")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','ORG_ADMIN')")
public class AdminJobIngestionController {

    private final JobIngestionService ingestionService;
    private final JobExpiryService expiryService;

    public AdminJobIngestionController(JobIngestionService ingestionService, JobExpiryService expiryService) {
        this.ingestionService = ingestionService;
        this.expiryService = expiryService;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return ingestionService.status();
    }

    @GetMapping("/runs")
    public List<Map<String, Object>> runs() {
        return ingestionService.runs();
    }

    @PostMapping("/run")
    public Map<String, Object> run() {
        return ingestionService.runIngestion("MANUAL");
    }

    @PostMapping("/retry")
    public Map<String, Object> retry() {
        return ingestionService.runIngestion("MANUAL_RETRY");
    }

    @PostMapping("/expire")
    public Map<String, Object> expire() {
        return Map.of("expired", expiryService.expireStaleJobs());
    }

    @GetMapping("/postings/{jobId}")
    public Map<String, Object> postingSource(@PathVariable Long jobId) {
        return ingestionService.postingSource(jobId);
    }
}
