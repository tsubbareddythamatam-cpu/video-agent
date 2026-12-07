package com.subba.videoagent.controller;

import com.subba.videoagent.agent.CostControlAgent;
import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.service.AgentRegistry;
import com.subba.videoagent.service.AgentRegistry.AgentInfo;
import com.subba.videoagent.service.PipelineService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class DashboardControllerTest {

    private final PipelineService pipeline = mock(PipelineService.class);
    private final AgentRegistry registry = mock(AgentRegistry.class);
    private final CostControlAgent costControl = mock(CostControlAgent.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders
                .standaloneSetup(new DashboardController(pipeline, registry, costControl))
                .build();
    }

    private static VideoJob job(VideoJob.Status status) {
        VideoJob job = new VideoJob("Topic");
        job.setStatus(status);
        return job;
    }

    @Test
    void overviewAggregatesJobsCostsAndAgents() throws Exception {
        when(pipeline.allJobs()).thenReturn(List.of(
                job(VideoJob.Status.WAITING_APPROVAL),
                job(VideoJob.Status.WAITING_APPROVAL),
                job(VideoJob.Status.POSTED)));
        when(costControl.getTodayTotalInr()).thenReturn(42.5);
        when(costControl.getTodayFlowCredits()).thenReturn(30);
        when(costControl.getDailyBudgetInr()).thenReturn(0.0);
        when(costControl.getProviderUseCounts()).thenReturn(Map.of("gemini", 7));
        when(registry.count()).thenReturn(22);

        mvc.perform(get("/api/dashboard/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalJobs").value(3))
                .andExpect(jsonPath("$.jobsByStatus.WAITING_APPROVAL").value(2))
                .andExpect(jsonPath("$.jobsByStatus.POSTED").value(1))
                .andExpect(jsonPath("$.todayCostInr").value(42.5))
                .andExpect(jsonPath("$.todayFlowCredits").value(30))
                .andExpect(jsonPath("$.dailyBudgetInr").value(0.0))
                .andExpect(jsonPath("$.providerUseCounts.gemini").value(7))
                .andExpect(jsonPath("$.registeredAgents").value(22));
    }

    @Test
    void overviewWithNoJobs() throws Exception {
        when(pipeline.allJobs()).thenReturn(List.of());
        when(costControl.getProviderUseCounts()).thenReturn(Map.of());

        mvc.perform(get("/api/dashboard/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalJobs").value(0));
    }

    @Test
    void agentsListsTheRegistry() throws Exception {
        when(registry.list()).thenReturn(List.of(
                new AgentInfo("ScriptAgent", "ScriptAgent", "UP"),
                new AgentInfo("VideoAgent", "VideoAgent", "UP")));

        mvc.perform(get("/api/dashboard/agents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("ScriptAgent"))
                .andExpect(jsonPath("$[0].health").value("UP"))
                .andExpect(jsonPath("$[1].name").value("VideoAgent"));
    }

    @Test
    void approvalsReturnsOnlyWaitingJobs() throws Exception {
        VideoJob waiting = job(VideoJob.Status.WAITING_APPROVAL);
        waiting.setId("job-9");
        when(pipeline.jobsByStatus(VideoJob.Status.WAITING_APPROVAL)).thenReturn(List.of(waiting));

        mvc.perform(get("/api/dashboard/approvals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("job-9"))
                .andExpect(jsonPath("$[0].status").value("WAITING_APPROVAL"));
        verify(pipeline).jobsByStatus(VideoJob.Status.WAITING_APPROVAL);
    }
}
