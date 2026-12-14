package com.srhcodeverse.harness;

import com.srhcodeverse.backend.jobs.source.JobSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Supplies the controlled local provider; no real external job board is contacted.
 * Outside the main app scan; imported explicitly by {@link HarnessApplication}.
 */
@Configuration(proxyBeanMethods = false)
public class HarnessProviderConfig {

    @Bean
    HarnessJobSource harnessJobSource(HarnessSignals signals,
                                      @Value("${harness.process:A}") String process) {
        return new HarnessJobSource(signals, process);
    }

    /**
     * Standing in for a slow provider HTTP call. It blocks on a database barrier
     * instead of a network socket so the test is deterministic and never depends
     * on an external service.
     */
    static class HarnessJobSource implements JobSource {

        private final HarnessSignals signals;
        private final String process;

        HarnessJobSource(HarnessSignals signals, String process) {
            this.signals = signals;
            this.process = process;
        }

        @Override
        public String name() {
            return "harness-provider";
        }

        @Override
        public java.util.List<DiscoveredJob> fetch(int limit) throws JobSourceException {
            signals.put("provider.entered." + process, "1");
            try {
                if (!signals.awaitValue("provider.open", "1", 180_000L)) {
                    throw new JobSourceException("controlled provider gate never opened");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new JobSourceException("provider I/O interrupted", ex);
            }
            String url = "https://harness.example.test/" + java.util.UUID.randomUUID();
            return java.util.List.of(new DiscoveredJob(
                    "Harness Java Developer", "Harness Co", "Bengaluru", "FULL_TIME",
                    "ON_SITE", "0-2 years", 1, "Controlled local provider posting",
                    url, url, java.util.UUID.randomUUID().toString(),
                    null, null, "INR", null, null, "Java"));
        }
    }
}
