package dev.schemaguard;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "schemaguard.storage.jdbc-url=")
@AutoConfigureMockMvc
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class,
        mergeMode = TestExecutionListeners.MergeMode.REPLACE_DEFAULTS)
class AnalysisApiTest {
    @Autowired MockMvc mvc;

    @Test void analyzesAndListsReport() throws Exception {
        mvc.perform(post("/api/analyze").contentType(MediaType.APPLICATION_JSON).content("""
            {"sql":"ALTER TABLE orders DROP COLUMN total;",
             "dependencies":[{"table":"orders","column":"total","consumer":"GET /orders"}]}
            """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.risk").value("HIGH"))
            .andExpect(jsonPath("$.score").value(90))
            .andExpect(jsonPath("$.findings[0].rolloutSteps").isArray());
        mvc.perform(get("/api/reports"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].report.risk").value("HIGH"));
    }

    @Test void rejectsBlankSql() throws Exception {
        mvc.perform(post("/api/analyze").contentType(MediaType.APPLICATION_JSON)
            .content("{\"sql\":\"\"}")).andExpect(status().isBadRequest());
    }
}

