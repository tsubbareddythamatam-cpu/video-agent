package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import org.springframework.beans.factory.annotation.Value;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.stereotype.Service;
@Service
public class VoiceGenerationAgent implements Agent {
    private final Path workDir;
    public VoiceGenerationAgent() { this.workDir = null; }
    public VoiceGenerationAgent(@Value("${video-agent.work-dir}") String workDir) throws IOException {
        this.workDir = Path.of(workDir);
        Files.createDirectories(workDir());
    }
    public String name() { return "VoiceGenerationAgent"; }
    public void run(VideoJob job) throws IOException, InterruptedException {
        if (workDir == null) {
            job.getAgentOutputs().put(name(), "Narration prepared from extracted dialog.");
            return;
        }
        Path dir = PostProductionSupport.baseDir(job, workDir.toString());
        String dialog = job.getAgentOutputs().getOrDefault("DialogExtractionAgent", "");
        Path narration = dir.resolve("narration.txt");
        Files.writeString(narration, dialog);
        Path voice = dir.resolve("voice.wav");
        ProcessBuilder tts = new ProcessBuilder("edge-tts", "--voice", "te-IN-ShrutiNeural",
                "--text", dialog.isBlank() ? job.getTopic() : dialog, "--write-media", voice.toString());
        try {
            Process p = tts.start();
            int exit = p.waitFor();
            if (exit == 0 && Files.size(voice) > 0) {
                job.getAgentOutputs().put(name(), voice.toString());
                return;
            }
        } catch (IOException ignored) {}
        PostProductionSupport.run(java.util.List.of("ffmpeg", "-y", "-f", "lavfi",
                "-i", "anullsrc=r=44100:cl=stereo", "-t",
                String.valueOf(job.getDurationSeconds()), "-c:a", "pcm_s16le", voice.toString()));
        job.getAgentOutputs().put(name(), "Fallback narration silence track: " + voice);
    }
    private Path workDir() {
        return workDir.resolve("post-production");
    }
}
