package com.srhcodeverse.backend.jobs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.jobs.entity.EmploymentType;
import com.srhcodeverse.backend.jobs.entity.JobIngestionRun;
import com.srhcodeverse.backend.jobs.entity.JobPosting;
import com.srhcodeverse.backend.jobs.entity.JobStatus;
import com.srhcodeverse.backend.jobs.entity.WorkArrangement;
import com.srhcodeverse.backend.jobs.repository.JobIngestionRunRepository;
import com.srhcodeverse.backend.jobs.repository.JobPostingRepository;
import com.srhcodeverse.backend.jobs.source.JobSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Daily job discovery and ingestion.
 *
 * Guarantees: up to 20 new verified postings per run, no invented data, duplicate
 * prevention, no concurrent runs, per-source failure isolation and recorded run
 * history. The scheduler runs independently of page visits.
 */
@Service
public class JobIngestionService {

    private static final Logger log = LoggerFactory.getLogger(JobIngestionService.class);
    public static final int MAX_NEW_JOBS = 20;
    public static final int EXPIRY_DAYS = 14;
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final int FETCH_RETRIES = 3;

    private final List<JobSource> sources;
    private final JobPostingRepository jobPostingRepository;
    private final JobIngestionRunRepository runRepository;
    private final ObjectMapper objectMapper;
    private final JobIngestionLockService lockService;
    private final JobIngestionWriteService writeService;
    private final IngestionLeaseHeartbeat heartbeat;
    private final DatabaseClock databaseClock;
    private final JobExperienceClassifier experienceClassifier;
    private final JobLocationEligibility locationEligibility;
    private final JobIngestionSchemaGuard schemaGuard;
    private final boolean ingestionEnabled;

    public JobIngestionService(List<JobSource> sources, JobPostingRepository jobPostingRepository,
                               JobIngestionRunRepository runRepository, ObjectMapper objectMapper,
                               DatabaseClock databaseClock,
                               JobIngestionLockService lockService, JobIngestionWriteService writeService,
                               IngestionLeaseHeartbeat heartbeat,
                               JobExperienceClassifier experienceClassifier,
                               JobLocationEligibility locationEligibility,
                               JobIngestionSchemaGuard schemaGuard,
                               @org.springframework.beans.factory.annotation.Value("${job.ingestion.enabled:false}") boolean ingestionEnabled) {
        this.sources = sources;
        this.jobPostingRepository = jobPostingRepository;
        this.runRepository = runRepository;
        this.objectMapper = objectMapper;
        this.lockService = lockService;
        this.writeService = writeService;
        this.heartbeat = heartbeat;
        this.databaseClock = databaseClock;
        this.experienceClassifier = experienceClassifier;
        this.locationEligibility = locationEligibility;
        this.schemaGuard = schemaGuard;
        this.ingestionEnabled = ingestionEnabled;
    }

    @Scheduled(cron = "${job.ingestion.cron:0 0 6 * * *}", zone = "Asia/Kolkata")
    public void scheduledRun() {
        if (!ingestionEnabled) {
            log.info("Scheduled job ingestion skipped: job.ingestion.enabled is false");
            return;
        }
        try {
            runIngestion("SCHEDULED");
        } catch (Exception ex) {
            log.error("Scheduled job ingestion failed", ex);
        }
    }

    public Map<String, Object> runIngestion(String triggerType) {
        if (!ingestionEnabled) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Job ingestion is disabled (job.ingestion.enabled=false)");
        }
        schemaGuard.assertDedupeKeyUniqueIndexPresent();
        Optional<String> acquired = lockService.acquire(JobIngestionLockService.INGESTION_LOCK);
        if (acquired.isEmpty()) {
            log.warn("Job ingestion skipped: the distributed ingestion lock is held by another instance");
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A job ingestion run is already in progress");
        }
        String owner = acquired.get();

        JobIngestionRun run = null;
        Throwable primaryFailure = null;
        try {
            // L3: renew the lease on its own thread for the whole run. The ingestion
            // thread performs provider I/O and short guarded writes only.
            heartbeat.start(owner);

            // Protected write transaction #1: verify ownership + lease, insert RUNNING row.
            run = writeService.startRun(owner, triggerType);

            int published = 0;
            int duplicates = 0;
            int rejected = 0;
            int discovered = 0;
            List<Map<String, Object>> sourceStats = new ArrayList<>();

            for (JobSource source : sources) {
                if (published >= MAX_NEW_JOBS) break;
                // Abort before doing any more work if the lease was already lost.
                heartbeat.assertOwner();
                Map<String, Object> stat = new LinkedHashMap<>();
                stat.put("source", source.name());
                int sourcePublished = 0;
                int sourceDuplicates = 0;
                int sourceUpdated = 0;
                int sourceRejected = 0;
                int sourceDiscovered = 0;
                try {
                    // Provider HTTP happens outside every database transaction.
                    List<JobSource.DiscoveredJob> fetched = fetchWithRetry(source, MAX_NEW_JOBS - published);
                    sourceDiscovered = fetched.size();
                    for (JobSource.DiscoveredJob raw : fetched) {
                        if (published >= MAX_NEW_JOBS) break;
                        heartbeat.assertOwner();
                        String invalidReason = validationError(raw);
                        if (invalidReason != null) {
                            sourceRejected++;
                            log.info("Rejected job from {}: {}", source.name(), invalidReason);
                            continue;
                        }
                        String dedupeKey = dedupeKey(raw);
                        if (!publishable(dedupeKey, raw)) {
                            sourceRejected++;
                            continue;
                        }
                        JobLocationEligibility.Result location = locationEligibility.classify(
                                raw.location(), raw.workArrangement(),
                                "REMOTE".equalsIgnoreCase(raw.workArrangement()), raw.description());
                        if (location.outcome() != JobLocationEligibility.Outcome.INDIA_ELIGIBLE) {
                            sourceRejected++;
                            log.info("Rejected job from {}: {} ({})", source.name(), location.reason(), location.outcome());
                            continue;
                        }
                        // Protected write transaction: ownership + dedupe check + insert/update.
                        JobIngestionWriteService.JobWriteResult result = writeService.persistJob(
                                owner, dedupeKey,
                                () -> toPosting(source, raw, dedupeKey),
                                existing -> applyUpdateFields(existing, raw));
                        switch (result.outcome()) {
                            case INSERTED -> {
                                sourcePublished++;
                                published++;
                            }
                            case DUPLICATE -> {
                                sourceDuplicates++;
                                if (result.changed()) sourceUpdated++;
                            }
                        }
                    }
                } catch (JobIngestionOwnershipException ownershipLost) {
                    // Ownership loss is not a source failure: never swallow it and
                    // never record it as a per-source error that lets the run continue.
                    throw ownershipLost;
                } catch (Exception ex) {
                    stat.put("error", ex.getMessage());
                    log.warn("Job source {} failed: {}", source.name(), ex.getMessage());
                }
                stat.put("discovered", sourceDiscovered);
                stat.put("published", sourcePublished);
                stat.put("duplicates", sourceDuplicates);
                stat.put("updated", sourceUpdated);
                stat.put("rejected", sourceRejected);
                sourceStats.add(stat);
                discovered += sourceDiscovered;
                duplicates += sourceDuplicates;
                rejected += sourceRejected;
            }

            boolean anyError = sourceStats.stream().anyMatch(stat -> stat.containsKey("error"));
            String sourceStatsJson = objectMapper.writeValueAsString(sourceStats);
            JobIngestionWriteService.RunCompletion completion = new JobIngestionWriteService.RunCompletion(
                    anyError ? "PARTIAL" : "SUCCESS", discovered, published, duplicates, rejected, sourceStatsJson);
            // Protected write transaction: ownership re-checked before finalization.
            JobIngestionRun finished = writeService.completeRun(owner, run.getId(), completion);
            log.info("Job ingestion finished: trigger={}, status={}, discovered={}, published={}, duplicates={}, rejected={}",
                    triggerType, finished.getStatus(), discovered, published, duplicates, rejected);
            return summary(finished);
        } catch (Exception ex) {
            primaryFailure = ex;
            // Failure finalization is itself ownership-guarded. Skip it entirely if
            // the lease is known to be lost, and never let a secondary write failure
            // mask the primary failure.
            if (run != null && run.getId() != null && !heartbeat.isOwnershipLost()
                    && !(ex instanceof JobIngestionOwnershipException)) {
                try {
                    writeService.failRun(owner, run.getId(), ex.getMessage());
                } catch (Exception failureWrite) {
                    log.warn("Could not persist FAILED status for run {}: {}",
                            run.getRunId(), failureWrite.getMessage());
                }
            }
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Job ingestion failed", ex);
        } finally {
            // close() waits for an in-flight renewal, so a late renewal can never
            // resurrect the lease after the run has released it. A failure while
            // closing the heartbeat must NEVER prevent the owner-conditional release.
            Throwable closeFailure = null;
            try {
                heartbeat.close();
            } catch (RuntimeException failure) {
                closeFailure = failure;
                log.warn("Heartbeat shutdown failed for ingestion owner {}: {}", owner, failure.getMessage());
            }

            try {
                lockService.release(JobIngestionLockService.INGESTION_LOCK, owner);
            } catch (RuntimeException releaseFailure) {
                if (primaryFailure != null) {
                    // L1: a cleanup failure is suppressed and never masks the primary.
                    primaryFailure.addSuppressed(releaseFailure);
                } else {
                    log.warn("Ingestion lock release failed after a successful run: {}",
                            releaseFailure.getMessage());
                }
            }

            // Only attach a close failure when there is a primary failure to protect;
            // otherwise a successful run is not failed by cleanup.
            if (primaryFailure != null && closeFailure != null) {
                primaryFailure.addSuppressed(closeFailure);
            }
        }
    }

    private List<JobSource.DiscoveredJob> fetchWithRetry(JobSource source, int limit) throws Exception {
        Exception last = null;
        for (int attempt = 1; attempt <= FETCH_RETRIES; attempt++) {
            try {
                return source.fetch(limit);
            } catch (Exception ex) {
                last = ex;
                if (attempt < FETCH_RETRIES) {
                    try {
                        Thread.sleep(200L * attempt);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        throw last == null ? new IllegalStateException("Source failed") : last;
    }

    // ------------------------------------------------------------ validation

    String validationError(JobSource.DiscoveredJob job) {
        if (blank(job.title()) || job.title().trim().length() > 200) return "Missing or invalid title";
        if (blank(job.company())) return "Missing company name";
        boolean remote = job.workArrangement() != null && job.workArrangement().equalsIgnoreCase("REMOTE");
        if (blank(job.location()) && !remote) return "Missing location";
        if (parseEmploymentType(job.employmentType()) == null) return "Missing or invalid employment type";
        if (resolveWorkArrangement(job) == null) return "Missing or invalid work arrangement";
        if (job.requiredExperienceYears() != null
                && (job.requiredExperienceYears() < 0 || job.requiredExperienceYears() > 50)) {
            return "Invalid experience requirement";
        }
        if (blank(job.description())) return "Missing description";
        if (!isHttpUrl(job.applyUrl())) return "Missing or invalid application URL";
        if (job.applicationDeadline() != null && job.applicationDeadline().isBefore(LocalDateTime.now(IST))) {
            return "Application deadline has passed";
        }
        return null;
    }

    /** Secondary sanity check: the application URL must be a valid absolute URI. */
    private boolean publishable(String dedupeKey, JobSource.DiscoveredJob job) {
        return dedupeKey != null && isHttpUrl(job.applyUrl());
    }

    private JobPosting toPosting(JobSource source, JobSource.DiscoveredJob raw, String dedupeKey) {
        LocalDateTime now = LocalDateTime.now(IST);
        String location = raw.location() == null ? "" : raw.location().trim();
        JobPosting job = new JobPosting();
        job.setTitle(raw.title().trim());
        job.setCompanyName(raw.company().trim());
        job.setDescription(raw.description().trim());
        job.setEmploymentType(parseEmploymentType(raw.employmentType()));
        job.setWorkArrangement(resolveWorkArrangement(raw));
        job.setLocation(location);
        job.setExperienceRequirement(trimToNull(raw.experienceRequirement()));
        job.setExperienceLevel(trimToNull(raw.experienceRequirement()));
        job.setExperienceCategory(experienceClassifier.classify(raw.requiredExperienceYears(),
                raw.experienceRequirement(), raw.description(), raw.employmentType()));
        job.setRequiredExperienceYears(raw.requiredExperienceYears());
        job.setSalaryMin(raw.salaryMin());
        job.setSalaryMax(raw.salaryMax());
        job.setCurrency(raw.currency() == null ? null : raw.currency().trim().toUpperCase(Locale.ROOT));
        job.setRequiredSkills(trimToNull(raw.skills()));
        job.setApplicationDeadline(raw.applicationDeadline());
        job.setStatus(JobStatus.PUBLISHED);
        job.setPublishedAt(raw.postedAt() != null ? raw.postedAt() : now);
        job.setSourceName(source.name());
        job.setSourceUrl(raw.sourceUrl() != null && !raw.sourceUrl().isBlank() ? raw.sourceUrl().trim() : raw.applyUrl().trim());
        job.setExternalId(trimToNull(raw.externalId()));
        job.setCanonicalUrl(canonicalUrl(raw.applyUrl()));
        job.setDedupeKey(dedupeKey);
        job.setDiscoveredAt(now);
        job.setLastVerifiedAt(now);
        job.setExpiresAt(now.plusDays(EXPIRY_DAYS));
        return job;
    }

    /**
     * Repeated ingestion updates an existing posting in place: the database id and
     * application relationships survive, null optional fields never erase useful
     * values, the original employer URL is kept when a new response omits it, and
     * closed/expired postings are never revived. Returns true when a field changed.
     *
     * <p>This method only mutates the entity. The caller ({@link JobIngestionWriteService})
     * owns the transaction and performs the save, so ownership validation and the
     * update commit atomically.</p>
     */
    private boolean applyUpdateFields(JobPosting job, JobSource.DiscoveredJob raw) {
        if (job.getStatus() != JobStatus.PUBLISHED && job.getStatus() != JobStatus.DRAFT) {
            return false;
        }
        boolean changed = false;
        if (!blank(raw.title()) && !raw.title().trim().equals(job.getTitle())) {
            job.setTitle(raw.title().trim()); changed = true;
        }
        if (!blank(raw.company()) && !raw.company().trim().equals(job.getCompanyName())) {
            job.setCompanyName(raw.company().trim()); changed = true;
        }
        if (!blank(raw.location()) && !raw.location().trim().equals(job.getLocation())) {
            job.setLocation(raw.location().trim()); changed = true;
        }
        if (!blank(raw.description()) && !raw.description().trim().equals(job.getDescription())) {
            job.setDescription(raw.description().trim()); changed = true;
        }
        EmploymentType employmentType = parseEmploymentType(raw.employmentType());
        if (employmentType != null && employmentType != job.getEmploymentType()) {
            job.setEmploymentType(employmentType); changed = true;
        }
        WorkArrangement arrangement = resolveWorkArrangement(raw);
        if (arrangement != null && arrangement != job.getWorkArrangement()) {
            job.setWorkArrangement(arrangement); changed = true;
        }
        if (raw.requiredExperienceYears() != null
                && !raw.requiredExperienceYears().equals(job.getRequiredExperienceYears())) {
            job.setRequiredExperienceYears(raw.requiredExperienceYears()); changed = true;
        }
        if (!blank(raw.experienceRequirement())
                && !raw.experienceRequirement().trim().equals(job.getExperienceRequirement())) {
            job.setExperienceRequirement(raw.experienceRequirement().trim());
            job.setExperienceLevel(raw.experienceRequirement().trim()); changed = true;
        }
        if (raw.salaryMin() != null) job.setSalaryMin(raw.salaryMin());
        if (raw.salaryMax() != null) job.setSalaryMax(raw.salaryMax());
        if (!blank(raw.currency())) job.setCurrency(raw.currency().trim().toUpperCase(Locale.ROOT));
        if (raw.applicationDeadline() != null) job.setApplicationDeadline(raw.applicationDeadline());
        if (!blank(raw.skills()) && !raw.skills().trim().equals(job.getRequiredSkills())) {
            job.setRequiredSkills(raw.skills().trim()); changed = true;
        }
        if (!blank(raw.sourceUrl()) && !raw.sourceUrl().trim().equals(job.getSourceUrl())) {
            job.setSourceUrl(raw.sourceUrl().trim()); changed = true;
        }
        if (!blank(raw.applyUrl())) job.setCanonicalUrl(canonicalUrl(raw.applyUrl()));
        job.setExperienceCategory(experienceClassifier.classify(raw.requiredExperienceYears(),
                raw.experienceRequirement(), raw.description(), raw.employmentType()));
        job.setLastVerifiedAt(LocalDateTime.now(IST));
        return changed;
    }
    // ---------------------------------------------------------------- dedupe

    String dedupeKey(JobSource.DiscoveredJob job) {
        String canonical = canonicalUrl(job.applyUrl());
        if (canonical == null) return null;
        String raw = normalizeText(job.company()) + "|" + normalizeText(job.title()) + "|"
                + normalizeText(job.location()) + "|" + canonical;
        return sha256(raw);
    }

    /** Lowercase host/path, strip fragments and common tracking parameters. */
    String canonicalUrl(String url) {
        try {
            URI uri = URI.create(url.trim());
            if (uri.getHost() == null) return null;
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            String path = uri.getPath() == null ? "" : uri.getPath().replaceAll("/+$", "");
            String query = "";
            if (uri.getRawQuery() != null) {
                query = java.util.Arrays.stream(uri.getRawQuery().split("&"))
                        .filter(part -> {
                            String key = part.split("=", 2)[0].toLowerCase(Locale.ROOT);
                            return !(key.startsWith("utm_") || key.equals("gclid") || key.equals("fbclid")
                                    || key.equals("mc_cid") || key.equals("mc_eid") || key.equals("ref"));
                        })
                        .sorted()
                        .reduce((a, b) -> a + "&" + b).orElse("");
            }
            return "https://" + host + path + (query.isEmpty() ? "" : "?" + query);
        } catch (Exception ex) {
            return null;
        }
    }

    private String normalizeText(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ").trim();
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    // ---------------------------------------------------------------- stats

    public Map<String, Object> status() {
        LocalDateTime dayStart = LocalDate.now(IST).atStartOfDay();
        LocalDateTime dayEnd = dayStart.plusDays(1);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalActiveJobs", jobPostingRepository.countByStatus(JobStatus.PUBLISHED));
        out.put("jobsDiscoveredToday", jobPostingRepository.countByDiscoveredAtBetween(dayStart, dayEnd));
        out.put("jobsPublishedToday", jobPostingRepository.countByStatusAndDiscoveredAtBetween(
                JobStatus.PUBLISHED, dayStart, dayEnd));
        out.put("expiredJobs", jobPostingRepository.countByStatus(JobStatus.EXPIRED));
        Map<String, Long> sourceWise = new LinkedHashMap<>();
        for (Object[] row : jobPostingRepository.countGroupedBySource()) {
            sourceWise.put(String.valueOf(row[0]), (Long) row[1]);
        }
        out.put("sourceWise", sourceWise);
        JobIngestionRun latest = runRepository.findFirstByOrderByStartedAtDesc().orElse(null);
        out.put("rejectedDuringValidation", latest == null ? 0 : latest.getRejected());
        out.put("duplicateJobsSkipped", latest == null ? 0 : latest.getDuplicates());
        out.put("lastSuccessfulRun", runRepository.findFirstByStatusOrderByFinishedAtDesc("SUCCESS")
                .map(this::summary).orElse(null));
        out.put("lastRun", latest == null ? null : summary(latest));
        out.put("lastSchedulerError", runRepository.findAll().stream()
                .filter(run -> run.getErrorMessage() != null && !run.getErrorMessage().isBlank())
                .reduce((first, second) -> second).map(JobIngestionRun::getErrorMessage).orElse(null));
        return out;
    }

    public List<Map<String, Object>> runs() {
        return runRepository.findTop20ByOrderByStartedAtDesc().stream().map(this::summary).toList();
    }

    public Map<String, Object> postingSource(Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job not found"));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", job.getId());
        out.put("title", job.getTitle());
        out.put("companyName", job.getCompanyName());
        out.put("sourceName", job.getSourceName());
        out.put("sourceUrl", job.getSourceUrl());
        out.put("externalId", job.getExternalId());
        out.put("canonicalUrl", job.getCanonicalUrl());
        out.put("dedupeKey", job.getDedupeKey());
        out.put("discoveredAt", job.getDiscoveredAt());
        out.put("lastVerifiedAt", job.getLastVerifiedAt());
        out.put("expiresAt", job.getExpiresAt());
        out.put("status", job.getStatus() == null ? null : job.getStatus().name());
        return out;
    }

    private Map<String, Object> summary(JobIngestionRun run) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("runId", run.getRunId());
        out.put("triggerType", run.getTriggerType());
        out.put("status", run.getStatus());
        out.put("startedAt", run.getStartedAt());
        out.put("finishedAt", run.getFinishedAt());
        out.put("discovered", run.getDiscovered());
        out.put("published", run.getPublished());
        out.put("duplicates", run.getDuplicates());
        out.put("rejected", run.getRejected());
        out.put("expired", run.getExpired());
        out.put("errorMessage", run.getErrorMessage());
        out.put("sourceStats", run.getSourceStatsJson());
        return out;
    }

    // -------------------------------------------------------------- helpers

    private EmploymentType parseEmploymentType(String value) {
        return parseEnum(EmploymentType.class, value);
    }

    private WorkArrangement resolveWorkArrangement(JobSource.DiscoveredJob job) {
        WorkArrangement parsed = parseEnum(WorkArrangement.class, job.workArrangement());
        if (parsed != null) return parsed;
        if (job.location() != null && job.location().toLowerCase(Locale.ROOT).contains("remote")) {
            return WorkArrangement.REMOTE;
        }
        return job.location() == null || job.location().isBlank() ? null : WorkArrangement.ON_SITE;
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_'));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private boolean isHttpUrl(String value) {
        if (value == null || value.isBlank()) return false;
        try {
            URI uri = URI.create(value.trim());
            return uri.getHost() != null && ("https".equalsIgnoreCase(uri.getScheme())
                    || "http".equalsIgnoreCase(uri.getScheme()));
        } catch (Exception ex) {
            return false;
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
