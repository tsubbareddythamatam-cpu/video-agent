package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.springframework.stereotype.Service;
@Service
public class StyleProfileAgent implements Agent {
    private final ProviderManagerService providers;
    public StyleProfileAgent() { this.providers = null; }
    public StyleProfileAgent(ProviderManagerService providers) { this.providers = providers; }
    public String name() { return "StyleProfileAgent"; }
    public void run(VideoJob job) {
        if (providers == null) {
            job.getAgentOutputs().put(name(), "1080x1920 cinematic devotional style; warm palette; strict character rules.");
            return;
        }
        job.getAgentOutputs().put(name(), providers.chat(
                "Create a deterministic visual style profile.",
                "Create one profile for topic '" + job.getTopic() + "': 1080x1920, "
                + "cinematic devotional, Telugu-first, consistent characters, warm sacred palette, "
                + "soft golden third eye, no male nose ring."));
    }
}
