package com.subba.videoagent.controller;

import com.subba.videoagent.agent.AnalyticsAgent;
import com.subba.videoagent.model.VideoAnalytics;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * ANALYTICS API (Phase 3)
 *   POST /api/analytics/videos            { "url": "...", "platform": "youtube", "title": "...", "jobId": "optional" }
 *   GET  /api/analytics/videos            -> every recorded video with its stats
 *   PUT  /api/analytics/videos/{id}/stats { "views": 1200, "likes": 300, "comments": 25 } (any subset)
 */
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsAgent analytics;

    public AnalyticsController(AnalyticsAgent analytics) {
        this.analytics = analytics;
    }

    @PostMapping("/videos")
    public VideoAnalytics record(@RequestBody Map<String, String> body) {
        return analytics.record(body.get("url"), body.get("platform"), body.get("title"), body.get("jobId"));
    }

    @GetMapping("/videos")
    public List<VideoAnalytics> list() {
        return analytics.list();
    }

    @PutMapping("/videos/{id}/stats")
    public VideoAnalytics updateStats(@PathVariable String id, @RequestBody Map<String, Long> body) {
        return analytics.updateStats(id, body.get("views"), body.get("likes"), body.get("comments"));
    }
}
