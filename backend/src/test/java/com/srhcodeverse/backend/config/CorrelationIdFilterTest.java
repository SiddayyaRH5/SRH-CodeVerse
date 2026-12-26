package com.srhcodeverse.backend.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorrelationIdFilterTest {

    @Test
    void acceptsValidCorrelationIds() {
        assertTrue(CorrelationIdFilter.isSafeCorrelationId("req-12345678"));
        assertTrue(CorrelationIdFilter.isSafeCorrelationId("550e8400-e29b-41d4-a716-446655440000"));
        assertTrue(CorrelationIdFilter.isSafeCorrelationId("trace_abc.def-9876"));
    }

    @Test
    void rejectsUnsafeOrMalformedCorrelationIds() {
        assertFalse(CorrelationIdFilter.isSafeCorrelationId(null));
        assertFalse(CorrelationIdFilter.isSafeCorrelationId("short"));
        assertFalse(CorrelationIdFilter.isSafeCorrelationId("bad\nnewline-id"));
        assertFalse(CorrelationIdFilter.isSafeCorrelationId("has spaces here"));
        assertFalse(CorrelationIdFilter.isSafeCorrelationId("a".repeat(65)));
    }
}
