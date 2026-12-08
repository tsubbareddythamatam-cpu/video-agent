package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.springframework.stereotype.Service;

/**
 * AGENT 1 — SCRIPT
 * Turns a topic into a timed script for the requested video duration.
 * Telugu dialogue is always written in Telugu script, never transliteration.
 *
 * Talks to the model through ProviderManagerService (Phase 2 provider
 * layer): Gemini first, then OpenAI / Claude / DeepSeek / Ollama failover —
 * whichever providers are configured. If a fact-checked research brief is
 * attached to the job (POST /api/pipeline/research), it is given to the
 * model as extra context.
 */
@Service
public class ScriptAgent implements Agent {

    private static final String SYSTEM = """
            You are a script writer for Telugu devotional YouTube Shorts (channel: Aaradhya Telugu Channel).
            Rules:
            - Write for the exact requested duration.
            - Give timed beats covering the full duration.
            - Dialogue MUST be in Telugu script (e.g. నేనే మహాదేవుడు), short and powerful, one line only.
            - Male deities NEVER wear a nose ring. Shiva's third eye = soft golden light only, never fire.
            - End with a strong divine reveal moment.
            """;

    private final ProviderManagerService providers;

    public ScriptAgent(ProviderManagerService providers) {
        this.providers = providers;
    }

    @Override
    public String name() { return "ScriptAgent"; }

    @Override
    public void run(VideoJob job) {
        String user = "Write a " + job.getDurationSeconds()
                + "-second vertical video script for this topic: " + job.getTopic();
        if (job.getBrief() != null && !job.getBrief().isBlank()) {
            user += "\n\nUse this fact-checked research brief as context "
                  + "(stay faithful to it, do not invent facts beyond it):\n" + job.getBrief();
        }
        if (job.getRejectionReason() != null && !job.getRejectionReason().isBlank()) {
            user += "\n\nA previous version was rejected by the channel owner: \""
                  + job.getRejectionReason() + "\". Fix that in this version.";
        }
        String script = providers.chat(SYSTEM, user);
        job.setScript(script);
        job.setStatus(VideoJob.Status.SCRIPTED);
    }
}
