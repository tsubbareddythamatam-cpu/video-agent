package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

/**
 * AGENT 5 — COPYRIGHT CHECK
 * Runs after QC PASS and before metadata. Asks the chat model to assess the
 * copyright risk of this Short from the script and the planned audio:
 *   - film / movie songs or any reused commercial audio  -> HIGH
 *   - well-known copyrighted melodies, chants or clips    -> MEDIUM/HIGH
 *   - original script + AI-generated music               -> LOW
 * HIGH blocks the pipeline (status COPYRIGHT_BLOCKED) — a claim is only a
 * warning, but repeated reused-audio uploads are how channels collect them,
 * so nothing with HIGH risk ever reaches the approval gate.
 */
@Service
public class CopyrightCheckAgent implements Agent {

    private final ChatClient chat;

    public CopyrightCheckAgent(ChatClient.Builder builder) {
        this.chat = builder.build();
    }

    @Override
    public String name() { return "CopyrightCheckAgent"; }

    @Override
    public void run(VideoJob job) {
        String verdict = chat.prompt()
                .system("""
                        You are a YouTube copyright-risk assessor for a devotional Shorts channel.
                        Judge ONLY the material described: the script and the planned audio source.
                        Reply in EXACTLY this format:
                        Line 1: LOW or MEDIUM or HIGH
                        Line 2 onwards: short reasons, naming the risky element if any.
                        Rules:
                        - HIGH: the audio is, or is based on, a film/movie song, a commercial
                          recording, or any reused third-party audio or video footage.
                        - MEDIUM: traditional or public-domain material performed in a way that
                          could match a copyrighted recording, or anything you are unsure about.
                        - LOW: original script and dialogue, AI-generated or self-recorded music,
                          no third-party material.
                        When in doubt between two levels, choose the higher one.
                        """)
                .user("Script:\n" + job.getScript()
                        + "\n\nPlanned audio: " + job.getPlannedAudio())
                .call()
                .content();

        job.setCopyrightReport(verdict);
        String risk = "MEDIUM";
        if (verdict != null) {
            String firstLine = verdict.strip().split("\\R", 2)[0].strip().toUpperCase();
            if (firstLine.startsWith("LOW")) risk = "LOW";
            else if (firstLine.startsWith("HIGH")) risk = "HIGH";
            else if (firstLine.startsWith("MEDIUM")) risk = "MEDIUM";
        }
        job.setCopyrightRisk(risk);
        job.setStatus("HIGH".equals(risk)
                ? VideoJob.Status.COPYRIGHT_BLOCKED
                : VideoJob.Status.COPYRIGHT_PASSED);
    }
}
