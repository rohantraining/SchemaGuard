package dev.schemaguard;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/dependencies")
public class DependencyController {
    private final QueryDependencyImporter importer;
    public DependencyController(QueryDependencyImporter importer) { this.importer = importer; }

    @PostMapping("/extract")
    public QueryDependencyImporter.Result extract(@RequestBody QueryDependencyImporter.Request request) {
        try { return importer.extract(request); }
        catch (IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage()); }
    }
}

