package com.subba.videoagent.event;

import java.time.Instant;
import java.util.Map;

/**
 * EVENT ENVELOPE — every lifecycle event the pipeline publishes.
 * eventId makes consumers idempotent: the same event delivered twice is
 * processed once.
 */
public record PipelineEvent(
        String eventId,
        String type,                    // JOB_CREATED, STAGE_COMPLETED, WAITING_APPROVAL, APPROVED, REJECTED, POSTED, COST_RECORDED
        String jobId,
        Instant timestamp,
        Map<String, Object> payload) {

    public static final String TOPIC_JOBS = "video-factory.jobs";
    public static final String TOPIC_COSTS = "video-factory.costs";
}
