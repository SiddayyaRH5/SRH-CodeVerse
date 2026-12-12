package com.srhcodeverse.backend.jobs.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvExporterTest {

    @Test
    void prefixesSpreadsheetFormulaCharacters() {
        assertEquals("'=cmd|calc", CsvExporter.escape("=cmd|calc"));
        assertEquals("'+1+1", CsvExporter.escape("+1+1"));
        assertEquals("'-2", CsvExporter.escape("-2"));
        assertEquals("'@SUM(A1)", CsvExporter.escape("@SUM(A1)"));
    }

    @Test
    void quotesCommasQuotesAndNewlines() {
        assertEquals("\"a,b\"", CsvExporter.escape("a,b"));
        assertEquals("\"he said \"\"hi\"\"\"", CsvExporter.escape("he said \"hi\""));
        assertEquals("\"line\nbreak\"", CsvExporter.escape("line\nbreak"));
        assertEquals("plain", CsvExporter.escape("plain"));
        assertEquals("", CsvExporter.escape(null));
    }

    @Test
    void buildsRowsWithPerFieldEscaping() {
        assertEquals("a,\"b,c\",'@x,plain",
                CsvExporter.row(List.of("a", "b,c", "@x", "plain")));
    }
}
