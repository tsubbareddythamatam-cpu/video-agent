package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import org.springframework.stereotype.Service;
@Service
public class DialogExtractionAgent implements Agent {
    public String name() { return "DialogExtractionAgent"; }
    public void run(VideoJob job) {
        String script = job.getScript() == null ? "" : job.getScript();
        String[] lines = script.replaceAll("(?m)^\\[[^]]+]\\s*", "")
                .split("\\R");
        StringBuilder spoken = new StringBuilder();
        for (String line : lines) {
            String clean = line.strip();
            if (!clean.isBlank()) spoken.append(clean).append(' ');
        }
        job.getAgentOutputs().put(name(), spoken.toString().strip());
    }
}
