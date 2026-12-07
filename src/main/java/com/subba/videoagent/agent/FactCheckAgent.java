package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.springframework.stereotype.Service;

/**
 * RESEARCH AGENT 4 — FACT CHECK
 * Takes ResearchAgent's raw brief and returns a cleaned version: claims
 * that are wrong or unsupported are corrected or removed, and anything
 * uncertain is marked [UNVERIFIED] instead of being stated as fact.
 * Only this checked brief is allowed to flow into ScriptAgent.
 */
@Service
public class FactCheckAgent implements Agent {

    private final ProviderManagerService providers;

    public FactCheckAgent(ProviderManagerService providers) {
        this.providers = providers;
    }

    @Override
    public String name() { return "FactCheckAgent"; }

    /** Returns the checked brief, keeping the STORY/KEY FACTS/NAMES/EMOTIONAL CORE format. */
    public String check(String topic, String rawBrief) {
        return providers.chat("""
                You are a strict fact checker for devotional content. Review the brief:
                - Correct anything that contradicts the well-known traditional story.
                - DELETE claims you cannot support; never replace them with guesses.
                - Mark anything genuinely uncertain with [UNVERIFIED] at the line start.
                - Fix wrong Telugu spellings of names.
                Output ONLY the cleaned brief in the same format
                (STORY / KEY FACTS / NAMES / EMOTIONAL CORE). No commentary about your edits.
                """,
                "Topic: " + topic + "\n\nBrief to check:\n" + rawBrief);
    }

    @Override
    public void run(VideoJob job) {
        if (job.getBrief() != null && !job.getBrief().isBlank()) {
            job.setBrief(check(job.getTopic(), job.getBrief()));
        }
    }
}
