package com.srhcodeverse.backend.jobs.source;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** SSRF protection for operator-configured feed URLs. */
class HostSafetyTest {

    @Test
    void rejectsNonHttpSchemesAndMissingHosts() {
        assertThrows(IllegalArgumentException.class,
                () -> HostSafety.assertSafe(URI.create("ftp://example.com/feed"), Set.of()));
        assertThrows(IllegalArgumentException.class,
                () -> HostSafety.assertSafe(URI.create("file:///etc/passwd"), Set.of()));
    }

    @Test
    void rejectsLocalhostAndPrivateAddresses() {
        for (String url : new String[]{
                "http://localhost/feed",
                "http://127.0.0.1/feed",
                "http://10.0.0.5/feed",
                "http://192.168.1.10/feed",
                "http://169.254.169.254/latest/meta-data",
                "http://service.internal/feed"}) {
            assertThrows(IllegalArgumentException.class,
                    () -> HostSafety.assertSafe(URI.create(url), Set.of()), url);
        }
    }

    @Test
    void enforcesTheHostAllowlist() {
        assertThrows(IllegalArgumentException.class,
                () -> HostSafety.assertSafe(URI.create("https://jobs.acme.test/feed"), Set.of("careers.acme.test")));
        assertDoesNotThrow(
                () -> HostSafety.assertSafe(URI.create("https://93.184.216.34/feed"), Set.of("93.184.216.34")));
    }

    @Test
    void allowsPublicAddresses() {
        assertDoesNotThrow(() -> HostSafety.assertSafe(URI.create("https://93.184.216.34/feed"), Set.of()));
    }
}
