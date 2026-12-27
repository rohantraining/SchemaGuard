package dev.schemaguard;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class MigrationAnalyzerTest {
    private final MigrationAnalyzer analyzer = new MigrationAnalyzer();

    @Test void detectsDropAndConsumers() {
        var report = analyzer.analyze(new MigrationAnalyzer.Request(
            "ALTER TABLE orders DROP COLUMN total;", List.of(new MigrationAnalyzer.Dependency("orders", "total", "GET /orders"))));
        assertEquals("HIGH", report.risk());
        assertEquals(90, report.score());
        assertEquals(List.of("GET /orders"), report.findings().get(0).consumers());
    }
    @Test void recognizesSupportedOperations() {
        var report = analyzer.analyze(new MigrationAnalyzer.Request(
            "ALTER TABLE users ADD COLUMN nickname text; ALTER TABLE users ALTER COLUMN nickname SET NOT NULL;", null));
        assertEquals(2, report.findings().size());
        assertEquals("MEDIUM", report.risk());
    }
    @Test void flagsUnsupportedSql() {
        var report = analyzer.analyze(new MigrationAnalyzer.Request("CREATE TABLE example (id int);", null));
        assertFalse(report.warnings().isEmpty());
        assertEquals("MEDIUM", report.risk());
    }
    @Test void matchesCaseInsensitively() {
        var report = analyzer.analyze(new MigrationAnalyzer.Request("ALTER TABLE Users RENAME COLUMN Name TO full_name;",
            List.of(new MigrationAnalyzer.Dependency("users", "name", "profile"))));
        assertEquals("RENAME_COLUMN", report.findings().get(0).operation());
        assertEquals(List.of("profile"), report.findings().get(0).consumers());
    }
    @Test void flagsMultipleAlterActions() {
        var report = analyzer.analyze(new MigrationAnalyzer.Request(
            "ALTER TABLE users ADD COLUMN nickname text, DROP COLUMN name;", null));
        assertTrue(report.findings().isEmpty());
        assertFalse(report.warnings().isEmpty());
    }
    @Test void flagsRequiredNewColumn() {
        var report = analyzer.analyze(new MigrationAnalyzer.Request(
            "ALTER TABLE users ADD COLUMN nickname text NOT NULL;", null));
        assertEquals("MEDIUM", report.risk());
    }
}

