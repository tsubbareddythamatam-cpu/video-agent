package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import org.springframework.stereotype.Service;
@Service
public class StoryboardGenerationAgent implements Agent {
    public String name() { return "StoryboardGenerationAgent"; }
    public void run(VideoJob job) {
        int duration = job.getDurationSeconds();
        int first = Math.max(3, duration / 4);
        int second = Math.max(first, duration * 3 / 4);
        job.getAgentOutputs().put(name(),
                "Scene 1 0-" + first + "s: strong hook and first frame\n"
                + "Scene 2 " + first + "-" + second + "s: central action with visual continuity\n"
                + "Scene 3 " + second + "-" + duration + "s: climax and strong closing beat");
    }
}
