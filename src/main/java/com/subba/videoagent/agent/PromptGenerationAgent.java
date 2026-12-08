package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import org.springframework.stereotype.Service;
@Service
public class PromptGenerationAgent implements Agent {
    public String name() { return "PromptGenerationAgent"; }
    public void run(VideoJob job) {
        String prompt = job.getVideoPrompt();
        if (prompt == null || prompt.isBlank()) {
            prompt = "Create a " + job.getDurationSeconds() + "-second vertical devotional video.";
        }
        prompt += "\nStoryboard: " + job.getAgentOutputs().getOrDefault("StoryboardGenerationAgent", "");
        prompt += "\nStyle: " + job.getAgentOutputs().getOrDefault("StyleProfileAgent", "");
        prompt += "\nKeep character identity consistent; 1080x1920.";
        job.getAgentOutputs().put(name(), prompt.strip());
    }
}
