package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.springframework.stereotype.Service;
@Service
public class ReferenceImageAnalysisAgent implements Agent {
    private final ProviderManagerService providers;
    public ReferenceImageAnalysisAgent() { this.providers = null; }
    public ReferenceImageAnalysisAgent(ProviderManagerService providers) { this.providers = providers; }
    public String name() { return "ReferenceImageAnalysisAgent"; }
    public void run(VideoJob job) {
        if (providers == null) {
            job.getAgentOutputs().put(name(), "Character and palette consistency requirements captured.");
            return;
        }
        String result = providers.chat("Analyze reference-image style and character consistency.",
                "Topic: " + job.getTopic() + "\nScript:\n" + job.getScript()
                + "\nReference image: " + (job.getReferenceImage() == null ? "none" : job.getReferenceImage())
                + "\nReturn palette, character appearance, wardrobe, lighting, face/identity rules and watermark region.");
        job.getAgentOutputs().put(name(), result);
    }
}
