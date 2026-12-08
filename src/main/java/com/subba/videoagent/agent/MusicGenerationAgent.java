package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import org.springframework.beans.factory.annotation.Value;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Service;
@Service
public class MusicGenerationAgent implements Agent {
    private final Path workDir;
    public MusicGenerationAgent() { this.workDir = null; }
    public MusicGenerationAgent(@Value("${video-agent.work-dir}") String workDir) throws IOException {
        this.workDir = Path.of(workDir);
        Files.createDirectories(Path.of(workDir).resolve("post-production"));
    }
    public String name() { return "MusicGenerationAgent"; }
    public void run(VideoJob job) throws IOException, InterruptedException {
        if (workDir == null) {
            job.getAgentOutputs().put(name(), "Copyright-safe synthetic music profile prepared.");
            return;
        }
        Path dir = PostProductionSupport.baseDir(job, workDir.toString());
        Path music = dir.resolve("music.wav");
        PostProductionSupport.run(List.of("ffmpeg", "-y", "-f", "lavfi",
                "-i", "aevalsrc=0.035*sin(2*PI*220*t)+0.025*sin(2*PI*330*t):s=44100:d="
                        + job.getDurationSeconds(),
                "-af", "afade=t=in:ss=0:d=1,afade=t=out:st=" + Math.max(0, job.getDurationSeconds() - 1)
                        + ":d=1",
                "-c:a", "pcm_s16le", music.toString()));
        job.getAgentOutputs().put(name(), music.toString());
    }
}
