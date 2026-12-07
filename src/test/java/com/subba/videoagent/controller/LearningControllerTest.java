package com.subba.videoagent.controller;

import com.subba.videoagent.agent.LearningAgent;
import com.subba.videoagent.agent.LearningAgent.LearningReport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class LearningControllerTest {

    private final LearningAgent learning = mock(LearningAgent.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new LearningController(learning)).build();
    }

    @Test
    void rulesReturnsTheLatestReport() throws Exception {
        when(learning.analyse()).thenReturn(new LearningReport(
                List.of("Rule H1", "Rule H2"),
                List.of("Learned L1"),
                Map.of("totalJobs", 4, "publishedVideos", 2),
                "2026-12-07T10:00:00Z"));

        mvc.perform(get("/api/learning/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.humanRules[0]").value("Rule H1"))
                .andExpect(jsonPath("$.learnedRules[0]").value("Learned L1"))
                .andExpect(jsonPath("$.metrics.totalJobs").value(4))
                .andExpect(jsonPath("$.generatedAt").value("2026-12-07T10:00:00Z"));
        verify(learning).analyse();
    }
}
