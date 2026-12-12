package com.srhcodeverse.backend.jobs.service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Minimal, dependency-free CSV serialization with spreadsheet formula-injection
 * protection and correct quoting of commas, quotes and newlines.
 */
public final class CsvExporter {

    private CsvExporter() {
    }

    public static String escape(String value) {
        if (value == null) return "";
        String v = value;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        boolean needsQuoting = v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r");
        v = v.replace("\"", "\"\"");
        return needsQuoting ? "\"" + v + "\"" : v;
    }

    public static String row(List<String> values) {
        return values.stream().map(CsvExporter::escape).collect(Collectors.joining(","));
    }
}
