package dev.schemaguard;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class AnalysisController {
    private final MigrationAnalyzer analyzer;
    private final ReportHistory history;
    public AnalysisController(MigrationAnalyzer analyzer, ReportHistory history) {
        this.analyzer = analyzer;
        this.history = history;
    }

    @GetMapping("/health")
    public String health() { return "ok"; }

    @GetMapping("/workspace")
    public java.util.Map<String, String> workspace() {
        return java.util.Map.of("storage", history.storageStatus(), "analysisMode", "ON_DEMAND");
    }

    @GetMapping("/reports")
    public java.util.List<ReportHistory.Entry> reports() { return history.list(); }

    @PostMapping("/analyze")
    public MigrationAnalyzer.Report analyze(@RequestBody MigrationAnalyzer.Request request) {
        if (request.sql() == null || request.sql().isBlank() || request.sql().length() > 100000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SQL is required and must be at most 100000 characters");
        }
        try {
            var report = analyzer.analyze(request);
            history.save(report);
            return report;
        }
        catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }
}

