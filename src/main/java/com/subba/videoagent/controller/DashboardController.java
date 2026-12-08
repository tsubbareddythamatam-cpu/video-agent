package com.subba.videoagent.controller;

import com.subba.videoagent.agent.CostControlAgent;
import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.service.AgentRegistry;
import com.subba.videoagent.service.PipelineService;
import com.subba.videoagent.provider.FreeQuotaService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DASHBOARD BACKEND (Phase 2) — read-only numbers for the future UI:
 *   GET /api/dashboard/overview   jobs by status, today's cost + Flow credits, budget
 *   GET /api/dashboard/agents     every registered agent + health
 *   GET /api/dashboard/approvals  jobs parked at WAITING_APPROVAL (the approval queue)
 */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final PipelineService pipeline;
    private final AgentRegistry registry;
    private final CostControlAgent costControl;
    private final FreeQuotaService freeQuota;

    public DashboardController(PipelineService pipeline, AgentRegistry registry,
                               CostControlAgent costControl) {
        this(pipeline, registry, costControl, null);
    }

    @Autowired
    public DashboardController(PipelineService pipeline, AgentRegistry registry,
                               CostControlAgent costControl,
                               FreeQuotaService freeQuota) {
        this.pipeline = pipeline;
        this.registry = registry;
        this.costControl = costControl;
        this.freeQuota = freeQuota;
    }

    @GetMapping("/overview")
    public Map<String, Object> overview() {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (VideoJob job : pipeline.allJobs()) {
            byStatus.merge(job.getStatus().name(), 1L, Long::sum);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalJobs", pipeline.allJobs().size());
        out.put("jobsByStatus", byStatus);
        out.put("todayCostInr", costControl.getTodayTotalInr());
        out.put("todayFlowCredits", costControl.getTodayFlowCredits());
        out.put("dailyBudgetInr", costControl.getDailyBudgetInr());
        out.put("providerUseCounts", costControl.getProviderUseCounts());
        if (freeQuota != null) out.put("freeQuotaRemaining", freeQuota.remainingAll());
        out.put("registeredAgents", registry.count());
        return out;
    }

    @GetMapping("/agents")
    public List<AgentRegistry.AgentInfo> agents() {
        return registry.list();
    }

    @GetMapping("/approvals")
    public List<VideoJob> approvals() {
        return pipeline.jobsByStatus(VideoJob.Status.WAITING_APPROVAL);
    }
}
