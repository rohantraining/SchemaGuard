package dev.schemaguard;

import org.springframework.stereotype.Service;
import java.util.*;
import java.util.regex.*;

@Service
public class QueryDependencyImporter {
    public record Request(String query, String consumer) {}
    public record Result(List<MigrationAnalyzer.Dependency> dependencies, List<String> notes) {}
    private static final String IDENT = "[a-z_][a-z_0-9]*";
    private static final Pattern SELECT = Pattern.compile(
        "(?is)^\\s*SELECT\\s+(" + IDENT + "(?:\\s*,\\s*" + IDENT + ")*)\\s+FROM\\s+(" +
        IDENT + "(?:\\." + IDENT + ")?)(?:\\s+WHERE\\s+([^;]+))?\\s*;?\\s*$");

    public Result extract(Request request) {
        if (request == null || request.query() == null || request.query().length() > 10000 ||
                request.consumer() == null || request.consumer().isBlank() || request.consumer().length() > 200)
            throw new IllegalArgumentException("Provide a query up to 10000 characters and a consumer name up to 200 characters.");
        Matcher match = SELECT.matcher(request.query());
        if (!match.matches() || (match.group(3) != null &&
                Pattern.compile("(?i)\\b(SELECT|JOIN|UNION|INTERSECT|EXCEPT)\\b").matcher(match.group(3)).find()))
            throw new IllegalArgumentException("Use a single SELECT with explicit unquoted columns from one table. Joins, aliases and expressions are not supported.");
        String table = match.group(2).toLowerCase(Locale.ROOT);
        List<MigrationAnalyzer.Dependency> dependencies = Arrays.stream(match.group(1).split(","))
            .map(String::trim).map(s -> s.toLowerCase(Locale.ROOT)).distinct()
            .map(column -> new MigrationAnalyzer.Dependency(table, column, request.consumer().trim())).toList();
        List<String> notes = match.group(3) == null ? List.of("Only projected columns were imported.")
            : List.of("Only projected columns were imported. WHERE references require manual entry.");
        return new Result(dependencies, notes);
    }
}

