package com.srhcodeverse.backend.jobs.service;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class ResumeFileValidatorTest {

    private static final long MAX = ResumeFileValidator.DEFAULT_MAX_BYTES;

    @Test
    void acceptsPdfByMagicBytes() {
        byte[] pdf = "%PDF-1.7\ncontent".getBytes(StandardCharsets.US_ASCII);
        ResumeFileValidator.ValidatedResume result =
                ResumeFileValidator.validate(pdf, "resume.pdf", MAX);
        assertEquals(".pdf", result.extension());
        assertEquals("application/pdf", result.contentType());
    }

    @Test
    void rejectsTextDisguisedAsPdf() {
        byte[] text = "just plain text".getBytes(StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class,
                () -> ResumeFileValidator.validate(text, "resume.pdf", MAX));
    }

    @Test
    void rejectsPdfMagicWithWrongExtension() {
        byte[] pdf = "%PDF-1.7".getBytes(StandardCharsets.US_ASCII);
        assertThrows(IllegalArgumentException.class,
                () -> ResumeFileValidator.validate(pdf, "resume.exe", MAX));
    }

    @Test
    void acceptsRealDocxStructure() throws Exception {
        byte[] docx = docx();
        ResumeFileValidator.ValidatedResume result =
                ResumeFileValidator.validate(docx, "resume.docx", MAX);
        assertEquals(".docx", result.extension());
    }

    @Test
    void rejectsPlainZipRenamedToDocx() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("random.txt"));
            zip.write("hello".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        assertThrows(IllegalArgumentException.class,
                () -> ResumeFileValidator.validate(out.toByteArray(), "resume.docx", MAX));
    }

    @Test
    void rejectsOversizeFile() {
        byte[] pdf = "%PDF-1.7 large".getBytes(StandardCharsets.US_ASCII);
        assertThrows(IllegalArgumentException.class,
                () -> ResumeFileValidator.validate(pdf, "resume.pdf", 5));
    }

    @Test
    void rejectsEmptyFile() {
        assertThrows(IllegalArgumentException.class,
                () -> ResumeFileValidator.validate(new byte[0], "resume.pdf", MAX));
    }

    @Test
    void resolvesSafeFilenameWithinRoot() {
        Path base = Paths.get("build", "resumes").toAbsolutePath();
        Path resolved = ResumeFileValidator.resolveWithin(base, "abc123.pdf");
        assertEquals(base.resolve("abc123.pdf").normalize(), resolved);
    }

    @Test
    void rejectsPathTraversal() {
        Path base = Paths.get("build", "resumes").toAbsolutePath();
        assertThrows(IllegalArgumentException.class,
                () -> ResumeFileValidator.resolveWithin(base, "../evil.pdf"));
        assertThrows(IllegalArgumentException.class,
                () -> ResumeFileValidator.resolveWithin(base, "..\\evil.pdf"));
        assertThrows(IllegalArgumentException.class,
                () -> ResumeFileValidator.resolveWithin(base, "sub/evil.pdf"));
    }

    private byte[] docx() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zip.write("<Types/>".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write("<document/>".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return out.toByteArray();
    }
}
