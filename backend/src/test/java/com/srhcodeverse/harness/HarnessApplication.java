package com.srhcodeverse.harness;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.srhcodeverse.backend.jobs.service.IngestionLeaseHeartbeat;
import com.srhcodeverse.backend.jobs.service.JobExperienceClassifier;
import com.srhcodeverse.backend.jobs.service.JobIngestionLockService;
import com.srhcodeverse.backend.jobs.service.JobIngestionSchemaGuard;
import com.srhcodeverse.backend.jobs.service.JobIngestionService;
import com.srhcodeverse.backend.jobs.service.JobIngestionWriteService;
import com.srhcodeverse.backend.jobs.service.JobLocationEligibility;
import com.srhcodeverse.backend.jobs.service.RepositoryDatabaseClock;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Deliberately minimal Spring context for a real OS process participating in the
 * distributed lock. It wires only the job-ingestion lock/write/heartbeat stack,
 * the JPA repositories and the harness provider, so each child JVM has its own
 * application context, Hikari pool and heartbeat scheduler without the web stack.
 *
 * <p>Lives outside {@code com.srhcodeverse.backend} so the main application's
 * component scan never discovers it.</p>
 */
@Configuration(proxyBeanMethods = false)
@EnableAutoConfiguration
@EntityScan(basePackages = {
        "com.srhcodeverse.backend.entity",
        "com.srhcodeverse.backend.jobs.entity"
})
@EnableJpaRepositories(basePackages = "com.srhcodeverse.backend.jobs.repository")
@Import({
        HarnessSignals.class,
        HarnessProviderConfig.class,
        RepositoryDatabaseClock.class,
        JobIngestionSchemaGuard.class,
        JobIngestionLockService.class,
        JobIngestionWriteService.class,
        IngestionLeaseHeartbeat.class,
        JobExperienceClassifier.class,
        JobLocationEligibility.class,
        JobIngestionService.class
})
public class HarnessApplication {

    @Bean
    ObjectMapper objectMapper() {
        return new ObjectMapper();
    }
}
