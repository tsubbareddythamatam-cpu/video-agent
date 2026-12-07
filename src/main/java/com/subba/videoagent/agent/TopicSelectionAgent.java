package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.springframework.stereotype.Service;

/**
 * RESEARCH AGENT 2 — TOPIC SELECTION
 * Picks the single strongest topic out of TrendAnalysisAgent's candidates:
 * emotional pull for a Telugu devotional audience, visual potential for a
 * 10-second face-reveal Short, and fit with the channel's standing rules.
 */
@Service
public class TopicSelectionAgent implements Agent {

    private final ProviderManagerService providers;

    public TopicSelectionAgent(ProviderManagerService providers) {
        this.providers = providers;
    }

    @Override
    public String name() { return "TopicSelectionAgent"; }

    /**
     * Returns text whose first line is "TOPIC: <chosen topic>", followed by
     * a short REASON section. ResearchService parses the TOPIC line.
     */
    public String select(String niche, String candidates) {
        return providers.chat("""
                You select ONE topic for a 10-second Telugu devotional YouTube Short.
                Judge by: emotional pull, a strong single visual reveal moment, safety
                for a family/devotional audience, and fit with these channel rules:
                male deities never wear a nose ring; Shiva's third eye is soft golden
                light only, never fire.
                Reply in EXACTLY this format:
                TOPIC: <the chosen topic, one line>
                REASON: <2-3 lines why this one wins over the others>
                """,
                "Niche: " + niche + "\n\nCandidates:\n" + candidates);
    }

    /** Extracts the topic from a select() reply ("TOPIC: ..." line). */
    public static String parseTopic(String selection) {
        if (selection == null) return null;
        for (String line : selection.split("\\R")) {
            if (line.strip().toUpperCase().startsWith("TOPIC:")) {
                return line.substring(line.indexOf(':') + 1).strip();
            }
        }
        return null;
    }

    @Override
    public void run(VideoJob job) {
        // Standalone probe: selection needs the trend list, which
        // ResearchService supplies. Nothing to do on a bare job.
    }
}
