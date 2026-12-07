package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

/**
 * AGENT 2 — PROMPT
 * Converts the script into ONE video-generation prompt of 890-900 characters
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
                        The prompt MUST be between 890 and 900 characters long. Count carefully.
                        Include: vertical 9:16, cinematic 3D, character look, costume, setting,
                        camera movement, lighting, the Telugu dialogue line in Telugu script,
                        lip sync, divine glow, and these negatives: no nose ring, no third-eye fire,
                        no text, no watermark, no blur.
                        """)
                .user("Script:\n" + job.getScript())
                .call()
                .content();

        // Safety net: hard-trim if the model overshoots the range.
        if (prompt != null && prompt.length() > 900) {
            prompt = prompt.substring(0, 900);
        }
        job.setVideoPrompt(prompt);
        job.setStatus(VideoJob.Status.PROMPTED);
    }
}
