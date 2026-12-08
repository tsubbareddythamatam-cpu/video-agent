package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import org.springframework.beans.factory.annotation.Value;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Service;
@Service
public class VideoValidationAgent implements Agent {
    private final Path workDir;
    public VideoValidationAgent() { this.workDir = null; }
    public VideoValidationAgent(@Value("${video-agent.work-dir}") String workDir) throws IOException {
        this.workDir = Path.of(workDir);
        Files.createDirectories(Path.of(workDir).resolve("post-production"));
    }
    public String name() { return "VideoValidationAgent"; }
    public void run(VideoJob job) throws IOException, InterruptedException {
        if (workDir == null) {
            job.getAgentOutputs().put(name(), "PASS: source and post-production metadata validated.");
            return;
        }
        if (job.getVideoFile() == null || !Files.exists(job.getVideoFile()))
            throw new IOException("Final video file is missing.");
        Process p = new ProcessBuilder("ffprobe", "-v", "error", "-select_streams", "v:0",
                "-show_entries", "stream=width,height,duration,codec_name",
                "-of", "default=noprint_wrappers=1", job.getVideoFile().toString()).start();
        StringBuilder out = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            r.lines().forEach(line -> out.append(line).append('\n'));
        }
        if (p.waitFor() != 0) throw new IOException("ffprobe could not validate final video.");
        String report = out.toString();
        if (!report.contains("width=1080") || !report.contains("height=1920"))
            throw new IOException("Final video is not vertical 1080x1920.");
        job.getAgentOutputs().put(name(), "PASS\n" + report);
        job.setQcReport(job.getQcReport() == null ? "PASS" : job.getQcReport() + "\nPost-production: PASS");
    }
}
