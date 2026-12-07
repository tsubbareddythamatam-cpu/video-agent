package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * AGENT 7 — APPROVAL GATE
 * The human gate of the pipeline. When metadata is ready, this agent parks
 * the job in WAITING_APPROVAL and prints the review summary — nothing is
 * posted until a human calls POST /api/pipeline/{id}/approve.
 *
 * A human can instead reject with POST /api/pipeline/{id}/reject
 * { "reason": "...", "stage": "SCRIPT|PROMPT|VIDEO|METADATA" }, which sends
 * the job back to that stage and re-runs the pipeline from there.
 * PipelineService owns the approve/reject state changes; this agent owns
 * the parking + summary.
 */
@Service
public class ApprovalAgent implements Agent {

    private static final Logger log = LoggerFactory.getLogger(ApprovalAgent.class);

    @Override
    public String name() { return "ApprovalAgent"; }

    @Override
    public void run(VideoJob job) {
        job.setStatus(VideoJob.Status.WAITING_APPROVAL);
        log.info("""
                ===== WAITING FOR HUMAN APPROVAL =====
                Topic    : {}
                Title    : {}
                Tags     : {}
                QC       : {}
                Copyright: {} (risk)
                Cost     : Rs {} + {} Flow credits
                Approve  : POST /api/pipeline/{id}/approve
                Reject   : POST /api/pipeline/{id}/reject  {"reason":"...","stage":"SCRIPT|PROMPT|VIDEO|METADATA"}
                ======================================""",
                job.getTopic(),
                job.getTitle(),
                job.getTags(),
                firstLine(job.getQcReport()),
                job.getCopyrightRisk(),
                job.getEstimatedCostInr(),
                job.getFlowCreditsUsed());
    }

    private String firstLine(String text) {
        if (text == null || text.isBlank()) return "-";
        return text.strip().split("\\R", 2)[0];
    }
}
