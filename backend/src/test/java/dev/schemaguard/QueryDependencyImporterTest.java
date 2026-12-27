package dev.schemaguard;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class QueryDependencyImporterTest {
    private final QueryDependencyImporter importer = new QueryDependencyImporter();

    @Test void extractsProjectedColumns() {
        var result = importer.extract(new QueryDependencyImporter.Request(
            "SELECT id, total FROM public.orders WHERE id = 1;", "BillingService"));
        assertEquals(List.of(new MigrationAnalyzer.Dependency("public.orders", "id", "BillingService"),
            new MigrationAnalyzer.Dependency("public.orders", "total", "BillingService")), result.dependencies());
        assertTrue(result.notes().get(0).contains("WHERE"));
    }
    @Test void rejectsAmbiguousQueries() {
        assertThrows(IllegalArgumentException.class, () -> importer.extract(new QueryDependencyImporter.Request(
            "SELECT * FROM orders JOIN users ON orders.id = users.id", "BillingService")));
        assertThrows(IllegalArgumentException.class, () -> importer.extract(new QueryDependencyImporter.Request(
            "SELECT id FROM orders WHERE id IN (SELECT id FROM users)", "BillingService")));
    }
}

