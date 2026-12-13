package com.srhcodeverse.backend.jobs.source;

import java.net.InetAddress;
import java.net.URI;
import java.util.Locale;
import java.util.Set;

/**
 * SSRF protection for outbound feed requests. Feed URLs come from operator
 * configuration, never from a request, and are additionally validated here:
 * http(s) only, host allowlist when configured, and rejection of loopback,
 * private, link-local and local addresses (including DNS results).
 */
public final class HostSafety {

    private HostSafety() {
    }

    public static void assertSafe(URI uri, Set<String> allowedHosts) {
        if (uri == null || uri.getScheme() == null
                || !(uri.getScheme().equalsIgnoreCase("https") || uri.getScheme().equalsIgnoreCase("http"))) {
            throw new IllegalArgumentException("Only http(s) feed URLs are allowed");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Feed URL must include a host");
        }
        String normalized = host.toLowerCase(Locale.ROOT);
        if (normalized.equals("localhost") || normalized.endsWith(".local") || normalized.endsWith(".internal")) {
            throw new IllegalArgumentException("Feed host is not allowed: " + normalized);
        }
        if (!allowedHosts.isEmpty() && !allowedHosts.contains(normalized)) {
            throw new IllegalArgumentException("Feed host is not in the allowlist: " + normalized);
        }
        try {
            for (InetAddress address : InetAddress.getAllByName(normalized)) {
                if (address.isAnyLocalAddress() || address.isLoopbackAddress()
                        || address.isLinkLocalAddress() || address.isSiteLocalAddress()
                        || address.isMulticastAddress()) {
                    throw new IllegalArgumentException("Feed host resolves to a private address: " + normalized);
                }
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Feed host could not be validated: " + normalized);
        }
    }
}
