package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.springframework.stereotype.Service;
@Service
public class ReferenceVideoAnalysisAgent implements Agent {
    private final ProviderManagerService providers;
    public ReferenceVideoAnalysisAgent() { this.providers = null; }
    public ReferenceVideoAnalysisAgent(ProviderManagerService providers) { this.providers = providers; }
    public String name() { return "ReferenceVideoAnalysisAgent"; }
    public void run(VideoJob job) {
        if (providers == null) {
            job.getAgentOutputs().put(name(), "Shot analysis: 3-beat vertical short with clean continuity.");
            return;
        }
        String result = providers.chat(
                "Analyze reference-video requirements for an AI short.",
                "Topic: " + job.getTopic() + "\nScript:\n" + job.getScript()
                + "\nReference video: " + (job.getReferenceVideo() == null ? "none" : job.getReferenceVideo())
                + "\nReturn concise sections: shots, camera, pacing, transitions, continuity, watermark location.");
        job.getAgentOutputs().put(name(), result);
    }
}
