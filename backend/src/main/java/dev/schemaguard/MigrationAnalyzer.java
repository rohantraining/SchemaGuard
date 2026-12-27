package dev.schemaguard;

import org.springframework.stereotype.Service;
import java.util.*;
import java.util.regex.*;

@Service
public class MigrationAnalyzer {
    public record Dependency(String table, String column, String consumer) {}
    public record Request(String sql, List<Dependency> dependencies) {}
    public record Finding(String operation, String table, String column, String severity,
                          List<String> consumers, String recommendation, List<String> rolloutSteps) {}
    public record Report(String risk, int score, List<Finding> findings, List<String> warnings) {}

    private static final Pattern ALTER = Pattern.compile("(?is)^ALTER\\s+TABLE\\s+(?:IF\\s+EXISTS\\s+)?([a-z_][a-z_0-9]*(?:\\.[a-z_][a-z_0-9]*)?)\\s+(.+)$");
    private static final Pattern DROP = Pattern.compile("(?is)^DROP\\s+COLUMN\\s+(?:IF\\s+EXISTS\\s+)?([a-z_][a-z_0-9]*)(?:\\s+(?:CASCADE|RESTRICT))?$");
    private static final Pattern RENAME = Pattern.compile("(?is)^RENAME\\s+COLUMN\\s+([a-z_][a-z_0-9]*)\\s+TO\\s+([a-z_][a-z_0-9]*)$");
    private static final Pattern TYPE = Pattern.compile("(?is)^ALTER\\s+COLUMN\\s+([a-z_][a-z_0-9]*)\\s+(?:SET\\s+DATA\\s+)?TYPE\\s+.+$");
    private static final Pattern NOT_NULL = Pattern.compile("(?is)^ALTER\\s+COLUMN\\s+([a-z_][a-z_0-9]*)\\s+SET\\s+NOT\\s+NULL$");
    private static final Pattern ADD = Pattern.compile("(?is)^ADD\\s+COLUMN\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?([a-z_][a-z_0-9]*)\\s+.+$");

    public Report analyze(Request request) {
        List<Finding> findings = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<Dependency> deps = request.dependencies() == null ? List.of() : request.dependencies();
        if (deps.size() > 1000 || deps.stream().anyMatch(d -> d == null ||
                d.table() == null || d.table().isBlank() || d.column() == null || d.column().isBlank() ||
                d.consumer() == null || d.consumer().isBlank()))
            throw new IllegalArgumentException("Provide up to 1000 dependencies with a table, column and consumer");
        // This deliberately supports a small SQL subset. Complex SQL is flagged for manual review.
        String sql = request.sql().replaceAll("(?m)^\\s*--[^\\r\\n]*", "");
        for (String raw : sql.split(";")) {
            String statement = raw.trim();
            if (statement.isEmpty()) continue;
            Matcher alter = ALTER.matcher(statement);
            if (!alter.matches()) { warnings.add("Unsupported statement: " + abbreviate(statement)); continue; }
            String table = alter.group(1).toLowerCase(Locale.ROOT);
            String action = alter.group(2).trim();
            // Commas may introduce additional ALTER actions or occur inside expressions.
            // Flag both until a full PostgreSQL parser is available.
            if (action.contains(",")) {
                warnings.add("Comma-containing ALTER requires manual review: " + abbreviate(action));
                continue;
            }
            Matcher drop = DROP.matcher(action), rename = RENAME.matcher(action), type = TYPE.matcher(action),
                    notNull = NOT_NULL.matcher(action), add = ADD.matcher(action);
            String operation, column, severity, recommendation;
            if (drop.matches()) {
                operation = "DROP_COLUMN"; column = drop.group(1); severity = "HIGH";
                recommendation = "Migrate consumers away from the column, verify usage has ceased, then drop it.";
            } else if (rename.matches()) {
                operation = "RENAME_COLUMN"; column = rename.group(1); severity = "HIGH";
                recommendation = "Add the replacement column, dual-write and backfill, switch reads, then retire the old column.";
            } else if (type.matches()) {
                operation = "ALTER_TYPE"; column = type.group(1); severity = "HIGH";
                recommendation = "Check type compatibility and table rewrite cost. Consider a parallel column and staged backfill.";
            } else if (notNull.matches()) {
                operation = "SET_NOT_NULL"; column = notNull.group(1); severity = "MEDIUM";
                recommendation = "Update writers, backfill existing nulls, and validate before enforcing the constraint.";
            } else if (add.matches()) {
                operation = "ADD_COLUMN"; column = add.group(1);
                severity = Pattern.compile("(?is)\\bNOT\\s+NULL\\b").matcher(action).find() ? "MEDIUM" : "LOW";
                recommendation = "Check defaults, nullability and lock behavior against the target PostgreSQL version.";
            } else { warnings.add("Unsupported ALTER action: " + abbreviate(action)); continue; }
            String normalizedColumn = column.toLowerCase(Locale.ROOT);
            List<String> consumers = deps.stream()
                    .filter(d -> table.equalsIgnoreCase(d.table()) && normalizedColumn.equalsIgnoreCase(d.column()))
                    .map(Dependency::consumer).distinct().sorted().toList();
            findings.add(new Finding(operation, table, normalizedColumn, severity, consumers, recommendation,
                    rolloutSteps(operation)));
        }
        int score = findings.stream().mapToInt(f -> switch (f.severity()) {
            case "HIGH" -> 75; case "MEDIUM" -> 45; default -> 15;
        }).max().orElse(0);
        if (findings.stream().anyMatch(f -> !f.consumers().isEmpty() && f.severity().equals("HIGH"))) score = 90;
        if (!warnings.isEmpty()) score = Math.max(score, 50);
        String risk = score >= 70 ? "HIGH" : score >= 40 ? "MEDIUM" : score > 0 ? "LOW" : "NONE";
        return new Report(risk, score, findings, warnings);
    }

    private String abbreviate(String s) { return s.length() > 100 ? s.substring(0, 100) + "…" : s; }

    private List<String> rolloutSteps(String operation) {
        return switch (operation) {
            case "DROP_COLUMN" -> List.of("Identify and migrate all readers and writers.",
                    "Verify the old column is no longer used and retain a recovery plan.",
                    "Drop the column in a separate deployment.");
            case "RENAME_COLUMN", "ALTER_TYPE" -> List.of(
                    "Evaluate adding a parallel column with the desired name or type.",
                    "Backfill in batches and reconcile values while keeping writes synchronized.",
                    "Switch readers and writers after validation.",
                    "Retire the old column after the rollback window.");
            case "SET_NOT_NULL" -> List.of("Update writers to supply non-null values.",
                    "Backfill existing nulls and verify the data.",
                    "Enforce the constraint after validation.");
            default -> List.of("Check defaults, existing rows and writer compatibility.",
                    "Evaluate lock duration on representative data.",
                    "Deploy and verify application behavior.");
        };
    }
}

