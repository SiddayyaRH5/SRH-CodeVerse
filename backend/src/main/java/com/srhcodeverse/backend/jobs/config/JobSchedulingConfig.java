package com.srhcodeverse.backend.jobs.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Enables @Scheduled job discovery and expiry (cron expressions are configurable). */
@Configuration
@EnableScheduling
public class JobSchedulingConfig {
}
