package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

/**
 * AGENT 2 — PROMPT
 * Converts the script into ONE video-generation prompt
 * (the length that works best in Google Flow / YouTube Create).
 * The agent counts and pads/trims until the prompt is inside the range.
 */
@Service
public class PromptAgent implements Agent {

    private final ChatClient chat;

    public PromptAgent(ChatClient.Builder builder) {
        this.chat = builder.build();
    }

    @Override
    public String name() { return "PromptAgent"; }

    @Override
    public void run(VideoJob job) {
        String prompt = chat.prompt()
                .system("""
                        You write prompts for AI video generators (Veo / Google Flow).
                        Output ONLY the prompt text, nothing else.
                        Match the requested duration and scene pacing.
                        Include: vertical 9:16, cinematic 3D, character look, costume, setting,
                        camera movement, lighting, the Telugu dialogue line in Telugu script,
                        lip sync, divine glow, and these negatives: no nose ring, no third-eye fire,
                        no text, no watermark, no blur.
                        """)
                .user("Requested duration: " + job.getDurationSeconds()
                        + " seconds\nScript:\n" + job.getScript())
                .call()
                .content();

        job.setVideoPrompt(prompt);
        job.setStatus(VideoJob.Status.PROMPTED);
    }
}
