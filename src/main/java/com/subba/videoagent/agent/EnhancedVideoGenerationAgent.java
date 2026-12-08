package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import org.springframework.stereotype.Service;
@Service
public class EnhancedVideoGenerationAgent implements Agent {
    public String name() { return "EnhancedVideoGenerationAgent"; }
    public void run(VideoJob job) {
        if (job.getVideoFile() == null) throw new IllegalStateException("No source video is available for enhancement.");
        job.getAgentOutputs().put(name(), "Source prepared for enhancement: " + job.getVideoFile());
    }
}
