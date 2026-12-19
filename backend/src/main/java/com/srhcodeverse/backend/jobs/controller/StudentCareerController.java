package com.srhcodeverse.backend.jobs.controller;

import com.srhcodeverse.backend.jobs.dto.StudentDtos;
import com.srhcodeverse.backend.jobs.service.CareerProfileService;
import com.srhcodeverse.backend.jobs.service.ResumeService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/student")
public class StudentCareerController {

    private static final Set<String> ADMIN_AUTHORITIES =
            Set.of("ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_ORG_ADMIN");

    private final ResumeService resumeService;
    private final CareerProfileService careerProfileService;

    public StudentCareerController(ResumeService resumeService, CareerProfileService careerProfileService) {
        this.resumeService = resumeService;
        this.careerProfileService = careerProfileService;
    }

    @GetMapping("/resumes")
    @PreAuthorize("hasRole('STUDENT')")
    public List<StudentDtos.ResumeResponse> listResumes(Authentication authentication) {
        return resumeService.list(authentication.getName());
    }

    @PostMapping(value = "/resumes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('STUDENT')")
    public StudentDtos.ResumeResponse uploadResume(@RequestPart("file") MultipartFile file,
                                                   @RequestParam(required = false) String label,
                                                   Authentication authentication) {
        return resumeService.upload(authentication.getName(), file, label);
    }

    @DeleteMapping("/resumes/{resumeId}")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<Void> deleteResume(@PathVariable Long resumeId, Authentication authentication) {
        resumeService.delete(authentication.getName(), resumeId);
        return ResponseEntity.noContent().build();
    }

    /** Owners and authorized administrators only; resumes are never public. */
    @GetMapping("/resumes/{resumeId}/download")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Resource> downloadResume(@PathVariable Long resumeId, Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> ADMIN_AUTHORITIES.contains(a.getAuthority()));
        ResumeService.Download download = resumeService.download(authentication.getName(), resumeId, admin);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(download.contentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM
                : MediaType.parseMediaType(download.contentType()));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(download.originalFileName() == null ? "resume" : download.originalFileName())
                .build());
        return new ResponseEntity<>(download.resource(), headers, HttpStatus.OK);
    }

    @GetMapping("/career-profile")
    @PreAuthorize("hasRole('STUDENT')")
    public StudentDtos.CareerProfileResponse getProfile(Authentication authentication) {
        return careerProfileService.get(authentication.getName());
    }

    @PutMapping("/career-profile")
    @PreAuthorize("hasRole('STUDENT')")
    public StudentDtos.CareerProfileResponse updateProfile(@RequestBody StudentDtos.CareerProfileRequest request,
                                                          Authentication authentication) {
        return careerProfileService.update(authentication.getName(), request);
    }
}
