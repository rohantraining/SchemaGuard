package dev.schemaguard;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.sql.*;
import java.time.Instant;
import java.util.*;

@Service
public class ReportHistory {
    public record Entry(String id, String createdAt, MigrationAnalyzer.Report report) {}
    private final ObjectMapper mapper;
    private final String url, username, password;
    private final Map<String, Entry> recent = new LinkedHashMap<>();

    public ReportHistory(ObjectMapper mapper,
            @Value("${schemaguard.storage.jdbc-url:}") String url,
            @Value("${schemaguard.storage.username:}") String username,
            @Value("${schemaguard.storage.password:}") String password) {
        this.mapper = mapper;
        this.url = url;
        this.username = username;
        this.password = password;
    }

    private boolean persistent() { return !url.isBlank(); }
    public String storageStatus() {
        if (!persistent()) return "MEMORY";
        try (Connection c = connect(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT 1")) {
            if (rs.next()) return "POSTGRESQL";
        } catch (SQLException e) { throw unavailable(); }
        throw unavailable();
    }
    private Connection connect() throws SQLException { return DriverManager.getConnection(url, username, password); }

    @PostConstruct
    void initialize() {
        if (!persistent()) return;
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.executeUpdate("CREATE TABLE IF NOT EXISTS schemaguard_reports (id VARCHAR(36) PRIMARY KEY, created_ms BIGINT NOT NULL, report_json TEXT NOT NULL)");
        } catch (SQLException e) {
            throw new IllegalStateException("Could not initialize PostgreSQL report storage", e);
        }
    }

    public synchronized Entry save(MigrationAnalyzer.Report report) {
        Entry entry = new Entry(UUID.randomUUID().toString(), Instant.now().toString(), report);
        if (!persistent()) {
            recent.put(entry.id(), entry);
            while (recent.size() > 50) recent.remove(recent.keySet().iterator().next());
            return entry;
        }
        try (Connection c = connect(); PreparedStatement s = c.prepareStatement(
                "INSERT INTO schemaguard_reports (id, created_ms, report_json) VALUES (?, ?, ?)")) {
            s.setString(1, entry.id());
            s.setLong(2, Instant.parse(entry.createdAt()).toEpochMilli());
            s.setString(3, mapper.writeValueAsString(report));
            s.executeUpdate();
            return entry;
        } catch (Exception e) { throw unavailable(); }
    }

    public synchronized List<Entry> list() {
        if (!persistent()) {
            List<Entry> entries = new ArrayList<>(recent.values());
            Collections.reverse(entries);
            return entries;
        }
        try (Connection c = connect(); PreparedStatement s = c.prepareStatement(
                "SELECT id, created_ms, report_json FROM schemaguard_reports ORDER BY created_ms DESC, id DESC LIMIT 50");
             ResultSet rs = s.executeQuery()) {
            List<Entry> entries = new ArrayList<>();
            while (rs.next()) entries.add(new Entry(rs.getString(1), Instant.ofEpochMilli(rs.getLong(2)).toString(),
                    mapper.readValue(rs.getString(3), MigrationAnalyzer.Report.class)));
            return entries;
        } catch (Exception e) { throw unavailable(); }
    }

    private ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Report storage is unavailable");
    }
}

