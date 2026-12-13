package com.srhcodeverse.backend.config;

import com.srhcodeverse.backend.service.SuperAdminBootstrapService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Runs the one-time bootstrap at startup only when explicitly enabled.
 * The secret is read from configuration and is never logged.
 */
@Component
public class SuperAdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrapRunner.class);

    private final SuperAdminBootstrapService service;

    @Value("${bootstrap.super-admin.enabled:false}")
    private boolean enabled;

    @Value("${bootstrap.super-admin.secret:}")
    private String secret;

    public SuperAdminBootstrapRunner(SuperAdminBootstrapService service) {
        this.service = service;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        try {
            Map<String, Object> result = service.bootstrap(secret);
            log.warn("SUPER_ADMIN bootstrap completed for {} (previous role: {}). "
                            + "REMOVE bootstrap.super-admin.enabled and bootstrap.super-admin.secret now.",
                    result.get("email"), result.get("previousRole"));
        } catch (RuntimeException ex) {
            log.warn("SUPER_ADMIN bootstrap did not run: {}", ex.getMessage());
        }
    }
}
