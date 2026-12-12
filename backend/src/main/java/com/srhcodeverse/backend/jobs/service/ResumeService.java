package com.srhcodeverse.backend.jobs.service;

import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.jobs.dto.StudentDtos;
import com.srhcodeverse.backend.jobs.entity.StudentResume;
import com.srhcodeverse.backend.jobs.repository.StudentResumeRepository;
import com.srhcodeverse.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.UUID;

@Service
public class ResumeService {

    private final StudentResumeRepository resumeRepository;
    private final UserRepository userRepository;
    private final Path storageDir;
    private final long maxBytes;

    public ResumeService(StudentResumeRepository resumeRepository,
                         UserRepository userRepository,
                         @Value("${codeverse.resume.storage-dir:./data/resumes}") String storageDir,
                         @Value("${codeverse.resume.max-size-bytes:5242880}") long maxBytes) {
        this.resumeRepository = resumeRepository;
        this.userRepository = userRepository;
        this.storageDir = Paths.get(storageDir).toAbsolutePath().normalize();
        this.maxBytes = maxBytes;
    }

    @Transactional(readOnly = true)
    public List<StudentDtos.ResumeResponse> list(String username) {
        User student = user(username);
        return resumeRepository.findByStudentOrderByCreatedAtDesc(student).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public StudentDtos.ResumeResponse upload(String username, MultipartFile file, String label) {
        User student = user(username);
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Resume file is required");
        }
        try {
            byte[] bytes = file.getBytes();
            ResumeFileValidator.ValidatedResume validated =
                    ResumeFileValidator.validate(bytes, file.getOriginalFilename(), maxBytes);

            Files.createDirectories(storageDir);
            String storedName = UUID.randomUUID().toString().replace("-", "") + validated.extension();
            Path target = ResumeFileValidator.resolveWithin(storageDir, storedName);
            Files.write(target, bytes, StandardOpenOption.CREATE_NEW);

            String originalName = sanitizeOriginalName(file.getOriginalFilename(), validated.extension());
            StudentResume resume = StudentResume.builder()
                    .student(student)
                    .originalFileName(originalName)
                    .storedFileName(storedName)
                    .contentType(validated.contentType())
                    .sizeBytes(bytes.length)
                    .label(label == null || label.isBlank() ? null : label.trim())
                    .build();
            return toResponse(resumeRepository.save(resume));
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not store resume");
        }
    }

    @Transactional(readOnly = true)
    public Download download(String username, Long resumeId, boolean admin) {
        User user = user(username);
        StudentResume resume = admin
                ? resumeRepository.findById(resumeId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"))
                : resumeRepository.findByIdAndStudent(resumeId, user)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"));

        Path path;
        try {
            path = ResumeFileValidator.resolveWithin(storageDir, resume.getStoredFileName());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found");
        }
        if (!Files.exists(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found");
        }
        Resource resource = new FileSystemResource(path);
        return new Download(resource, resume.getOriginalFileName(), resume.getContentType());
    }

    @Transactional
    public void delete(String username, Long resumeId) {
        User student = user(username);
        StudentResume resume = resumeRepository.findByIdAndStudent(resumeId, student)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"));
        try {
            Files.deleteIfExists(ResumeFileValidator.resolveWithin(storageDir, resume.getStoredFileName()));
        } catch (IOException ignored) {
            // Database record is still removed; an orphaned file is not exposed.
        }
        resumeRepository.delete(resume);
    }

    public record Download(Resource resource, String originalFileName, String contentType) {
    }

    private StudentDtos.ResumeResponse toResponse(StudentResume resume) {
        return new StudentDtos.ResumeResponse(resume.getId(), resume.getLabel(), resume.getOriginalFileName(),
                resume.getContentType(), resume.getSizeBytes(), resume.getCreatedAt());
    }

    private String sanitizeOriginalName(String original, String extension) {
        if (original == null || original.isBlank()) {
            return "resume" + extension;
        }
        String base = Paths.get(original).getFileName().toString();
        base = base.replaceAll("[\\r\\n\"\\\\]", "_");
        return base.length() > 200 ? base.substring(base.length() - 200) : base;
    }

    private User user(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }
}
