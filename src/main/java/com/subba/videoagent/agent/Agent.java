package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;

/**
 * AGENT FRAMEWORK — the common contract every agent in the factory follows.
 *
 * Pipeline agents (Script, Prompt, Video, QC, ...) implement run() as their
 * pipeline step. On-demand agents (Community, Learning, Research, ...) are
 * driven through their own typed methods by services/controllers; their
 * run() is a lightweight probe that must not break the pipeline.
 *
 * AgentRegistry collects every Agent bean in the app, so the dashboard can
 * list the whole workforce and its health from one place.
 */
public interface Agent {

    /** Stable display name, e.g. "ScriptAgent". */
    String name();

    /** Do this agent's work on the job. Pipeline agents advance job.status. */
    void run(VideoJob job) throws Exception;

    /** UP when the agent is usable. Agents with config gates override this. */
    default String health() {
        return "UP";
    }
}
