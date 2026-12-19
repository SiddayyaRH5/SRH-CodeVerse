package com.srhcodeverse.backend.jobs.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Validates resume uploads by actual content (magic bytes), not extension alone,
 * and resolves storage paths safely against traversal.
 */
public final class ResumeFileValidator {

    public static final long DEFAULT_MAX_BYTES = 5L * 1024 * 1024;

    private ResumeFileValidator() {
    }

    public record ValidatedResume(String extension, String contentType) {
    }

    public static ValidatedResume validate(byte[] bytes, String originalFileName, long maxBytes) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("Resume file is empty");
        }
        if (bytes.length > maxBytes) {
            throw new IllegalArgumentException("Resume exceeds the maximum allowed size");
        }
        String name = originalFileName == null ? "" : originalFileName.toLowerCase(Locale.ROOT);

        boolean pdf = startsWith(bytes, "%PDF-".getBytes(StandardCharsets.US_ASCII));
        boolean zip = startsWith(bytes, new byte[]{0x50, 0x4B, 0x03, 0x04});
        boolean ole = startsWith(bytes, new byte[]{(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0,
                (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1});

        if (pdf && name.endsWith(".pdf")) {
            return new ValidatedResume(".pdf", "application/pdf");
        }
        if (zip && name.endsWith(".docx") && isDocx(bytes)) {
            return new ValidatedResume(".docx",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        }
        if (ole && name.endsWith(".doc")) {
            return new ValidatedResume(".doc", "application/msword");
        }
        throw new IllegalArgumentException("Unsupported resume. Upload a valid PDF, DOC or DOCX file.");
    }

    /**
     * Resolves a server-generated stored filename inside the storage root.
     * Rejects separators and traversal segments outright.
     */
    public static Path resolveWithin(Path base, String storedFileName) {
        if (storedFileName == null || storedFileName.isBlank()
                || storedFileName.contains("/") || storedFileName.contains("\\")
                || storedFileName.contains("..")) {
            throw new IllegalArgumentException("Invalid file reference");
        }
        Path root = base.toAbsolutePath().normalize();
        Path resolved = root.resolve(storedFileName).normalize();
        if (!resolved.startsWith(root)) {
            throw new IllegalArgumentException("Invalid file reference");
        }
        return resolved;
    }

    private static boolean isDocx(byte[] bytes) {
        boolean contentTypes = false;
        boolean document = false;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String entryName = entry.getName();
                if ("[Content_Types].xml".equals(entryName)) contentTypes = true;
                if ("word/document.xml".equals(entryName)) document = true;
                if (contentTypes && document) return true;
            }
        } catch (IOException ex) {
            return false;
        }
        return contentTypes && document;
    }

    private static boolean startsWith(byte[] bytes, byte[] prefix) {
        if (bytes.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if (bytes[i] != prefix[i]) return false;
        }
        return true;
    }
}
