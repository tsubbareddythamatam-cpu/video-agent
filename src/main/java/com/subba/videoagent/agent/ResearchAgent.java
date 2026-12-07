package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.springframework.stereotype.Service;

/**
 * RESEARCH AGENT 3 — RESEARCH
 * Builds the raw research brief for the chosen topic: the story/facts the
 * script must stay faithful to, key names and places (with correct Telugu
 * spellings), and the emotional core. This is raw material — FactCheckAgent
 * cleans it before anything reaches ScriptAgent.
 */
@Service
public class ResearchAgent implements Agent {

    private final ProviderManagerService providers;

    public ResearchAgent(ProviderManagerService providers) {
        this.providers = providers;
    }

    @Override
    public String name() { return "ResearchAgent"; }

    /** Returns the raw brief: STORY, KEY FACTS, NAMES, EMOTIONAL CORE. */
    public String research(String topic) {
        return providers.chat("""
                You are a researcher for Telugu devotional Shorts. Build a compact,
                factual brief for the topic given. Use well-known puranic/traditional
                sources only; do not invent events, names or places.
                Format:
                STORY: <the core story in 4-6 lines>
                KEY FACTS: <bullet lines, one fact each>
                NAMES: <important names with correct Telugu script spellings>
                EMOTIONAL CORE: <the one feeling the Short must land>
                """,
                "Topic: " + topic);
    }

    @Override
    public void run(VideoJob job) {
        job.setBrief(research(job.getTopic()));
    }
}
