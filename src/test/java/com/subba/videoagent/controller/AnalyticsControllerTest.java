package com.subba.videoagent.controller;

import com.subba.videoagent.agent.AnalyticsAgent;
import com.subba.videoagent.model.VideoAnalytics;
import com.subba.videoagent.support.TestExceptionAdvice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AnalyticsControllerTest {

    private final AnalyticsAgent analytics = mock(AnalyticsAgent.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders
                .standaloneSetup(new AnalyticsController(analytics))
                .setControllerAdvice(new TestExceptionAdvice())
                .build();
    }

    private static VideoAnalytics entry() {
        VideoAnalytics v = new VideoAnalytics();
        v.setId("a1");
        v.setUrl("https://youtube.com/shorts/x");
        v.setPlatform("youtube");
        v.setTitle("Title");
        v.setJobId("job-1");
        v.setViews(10);
        v.setLikes(2);
        v.setComments(1);
        return v;
    }

    private static final String JSON = MediaType.APPLICATION_JSON_VALUE;

    @Test
    void recordCreatesAnEntry() throws Exception {
        when(analytics.record("https://youtube.com/shorts/x", "youtube", "Title", "job-1"))
                .thenReturn(entry());

        mvc.perform(post("/api/analytics/videos").contentType(JSON).content(
                        "{\"url\":\"https://youtube.com/shorts/x\",\"platform\":\"youtube\","
                        + "\"title\":\"Title\",\"jobId\":\"job-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("a1"))
                .andExpect(jsonPath("$.platform").value("youtube"))
                .andExpect(jsonPath("$.views").value(10));
    }

    @Test
    void recordWithoutUrlIs400() throws Exception {
        when(analytics.record(any(), any(), any(), any()))
                .thenThrow(new IllegalArgumentException("url is required"));

        mvc.perform(post("/api/analytics/videos").contentType(JSON)
                        .content("{\"platform\":\"youtube\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listReturnsAllEntries() throws Exception {
        when(analytics.list()).thenReturn(List.of(entry()));

        mvc.perform(get("/api/analytics/videos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("a1"));
    }

    @Test
    void updateStatsForwardsAllThreeNumbers() throws Exception {
        VideoAnalytics updated = entry();
        updated.setViews(5000);
        updated.setLikes(300);
        updated.setComments(40);
        when(analytics.updateStats("a1", 5000L, 300L, 40L)).thenReturn(updated);

        mvc.perform(put("/api/analytics/videos/a1/stats").contentType(JSON)
                        .content("{\"views\":5000,\"likes\":300,\"comments\":40}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.views").value(5000))
                .andExpect(jsonPath("$.likes").value(300))
                .andExpect(jsonPath("$.comments").value(40));
        verify(analytics).updateStats("a1", 5000L, 300L, 40L);
    }

    @Test
    void updateStatsPartialBodyPassesNullsForTheRest() throws Exception {
        VideoAnalytics updated = entry();
        updated.setViews(99);
        when(analytics.updateStats("a1", 99L, null, null)).thenReturn(updated);

        mvc.perform(put("/api/analytics/videos/a1/stats").contentType(JSON)
                        .content("{\"views\":99}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.views").value(99));
    }

    @Test
    void updateStatsUnknownIdIs400() throws Exception {
        when(analytics.updateStats(anyString(), any(), any(), any()))
                .thenThrow(new IllegalArgumentException("Unknown analytics id: zz"));

        mvc.perform(put("/api/analytics/videos/zz/stats").contentType(JSON)
                        .content("{\"views\":1}"))
                .andExpect(status().isBadRequest());
    }
}
