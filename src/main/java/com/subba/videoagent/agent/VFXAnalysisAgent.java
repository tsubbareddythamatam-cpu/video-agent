package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.springframework.stereotype.Service;
@Service
public class VFXAnalysisAgent implements Agent {
    private final ProviderManagerService providers;
    public VFXAnalysisAgent() { this.providers = null; }
    public VFXAnalysisAgent(ProviderManagerService providers) { this.providers = providers; }
    public String name() { return "VFXAnalysisAgent"; }
    public void run(VideoJob job) {
        if (providers == null) {
            job.getAgentOutputs().put(name(), "Safe VFX plan: restrained glow and reveal transitions.");
            return;
        }
        job.getAgentOutputs().put(name(), providers.chat(
                "Design only safe, non-deceptive VFX for a vertical devotional short.",
                "Script:\n" + job.getScript()
                + "\nProtect correct deity identity. No nose rings on male deities. "
                + "Third eye is soft golden light, never fire."));
    }
}
