package com.subba.videoagent.controller;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.service.PipelineService;
import com.subba.videoagent.service.ResearchService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST API
 *   POST /api/pipeline/research       { "niche": "..." } -> research chain result (trends, topic, checked brief, compliance)
 *   POST /api/pipeline/run            { "topic": "...", "audio": "optional planned audio", "brief": "optional research brief" } -> { "jobId": "..." }
 *   GET  /api/pipeline/{id}           -> job state (script, prompt, QC, copyright, metadata, A/B variants, cost, links)
 *   POST /api/pipeline/{id}/resume    -> continue after dropping the Flow clip in work/inbox/
 *   POST /api/pipeline/{id}/approve   -> human approval at the gate (job must be WAITING_APPROVAL)
 *   POST /api/pipeline/{id}/reject    { "reason": "...", "stage": "SCRIPT|PROMPT|VIDEO|METADATA" }
 *   POST /api/pipeline/{id}/post      -> post to YouTube + Instagram (APPROVED jobs only)
 *   POST /api/pipeline/{id}/ab-winner { "variant": "<winning title or thumbnail text>" }
 *   POST /api/pipeline/{id}/localize  -> Hindi + English metadata variants on the job
 *   POST /api/pipeline/{id}/repurpose -> community-post + hooks pack (saved to work/repurpose/)
 */
@RestController
@RequestMapping("/api/pipeline")
public class PipelineController {

    private final PipelineService pipeline;
    private final ResearchService research;

    public PipelineController(PipelineService pipeline, ResearchService research) {
        this.pipeline = pipeline;
        this.research = research;
    }

    @PostMapping("/research")
    public ResearchService.ResearchResult research(@RequestBody Map<String, String> body) {
        return research.research(body.get("niche"));
    }

    @PostMapping("/run")
    public Map<String, String> run(@RequestBody Map<String, String> body) {
        String id = pipeline.start(body.get("topic"), body.get("audio"), body.get("brief"));
        return Map.of("jobId", id);
    }

    @GetMapping("/{id}")
    public VideoJob get(@PathVariable String id) {
        return pipeline.get(id);
    }

    @PostMapping("/{id}/resume")
    public VideoJob resume(@PathVariable String id) {
        return pipeline.resume(id);
    }

    @PostMapping("/{id}/approve")
    public VideoJob approve(@PathVariable String id) {
        return pipeline.approve(id);
    }

    @PostMapping("/{id}/reject")
    public VideoJob reject(@PathVariable String id, @RequestBody Map<String, String> body) {
        return pipeline.reject(id, body.get("reason"), body.get("stage"));
    }

    @PostMapping("/{id}/post")
    public VideoJob post(@PathVariable String id) {
        return pipeline.post(id);
    }

    @PostMapping("/{id}/ab-winner")
    public VideoJob abWinner(@PathVariable String id, @RequestBody Map<String, String> body) {
        return pipeline.recordAbWinner(id, body.get("variant"));
    }

    @PostMapping("/{id}/localize")
    public VideoJob localize(@PathVariable String id) {
        return pipeline.localize(id);
    }

    @PostMapping("/{id}/repurpose")
    public Map<String, String> repurpose(@PathVariable String id) {
        return Map.of("content", pipeline.repurpose(id));
    }
}
