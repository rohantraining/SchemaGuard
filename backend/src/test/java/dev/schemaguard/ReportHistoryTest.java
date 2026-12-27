package dev.schemaguard;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ReportHistoryTest {
    private final ReportHistory history = new ReportHistory(new ObjectMapper(), "", "", "");
    private final MigrationAnalyzer analyzer = new MigrationAnalyzer();

    @Test void storesNewestFirstAndBoundsMemory() {
        var report = analyzer.analyze(new MigrationAnalyzer.Request("ALTER TABLE users ADD COLUMN note text;", List.of()));
        for (int i = 0; i < 51; i++) history.save(report);
        assertEquals(50, history.list().size());
        assertEquals("LOW", history.list().get(0).report().risk());
        assertFalse(history.list().get(0).report().findings().get(0).rolloutSteps().isEmpty());
    }

    @Test void rejectsIncompleteReferences() {
        assertThrows(IllegalArgumentException.class, () -> analyzer.analyze(new MigrationAnalyzer.Request(
            "ALTER TABLE users DROP COLUMN name;", List.of(new MigrationAnalyzer.Dependency("users", "", "profile")))));
    }
}

