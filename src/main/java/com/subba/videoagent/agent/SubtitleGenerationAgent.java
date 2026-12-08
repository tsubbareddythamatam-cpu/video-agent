package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import org.springframework.beans.factory.annotation.Value;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
@Service
public class SubtitleGenerationAgent implements Agent {
    private final Path workDir;
    public SubtitleGenerationAgent() { this.workDir = null; }
    public SubtitleGenerationAgent(@Value("${video-agent.work-dir}") String workDir) throws IOException {
        this.workDir = Path.of(workDir);
        Files.createDirectories(Path.of(workDir).resolve("post-production"));
    }
    public String name() { return "SubtitleGenerationAgent"; }
    public void run(VideoJob job) throws IOException {
        if (workDir == null) {
            job.getAgentOutputs().put(name(), "Timed subtitles prepared from extracted dialog.");
            return;
        }
        Path dir = PostProductionSupport.baseDir(job, workDir.toString());
        Path srt = dir.resolve("subtitles.srt");
        String dialog = job.getAgentOutputs().getOrDefault("DialogExtractionAgent", job.getTopic());
        List<String> words = List.of(dialog.strip().split("\\s+"));
        int size = Math.max(1, (words.size() + 7) / 8);
        List<String> entries = new ArrayList<>();
        for (int i = 0, n = 1; i < words.size(); i += size, n++) {
            int end = Math.min(i + size, words.size());
            double start = (i * job.getDurationSeconds()) / (double) words.size();
            double stop = (end * job.getDurationSeconds()) / (double) words.size();
            entries.add(n + "\n" + time(start) + " --> " + time(stop) + "\n"
                    + String.join(" ", words.subList(i, end)));
        }
        if (entries.isEmpty()) entries.add("1\n00:00:00,000 --> " + time(job.getDurationSeconds()) + "\n" + job.getTopic());
        Files.writeString(srt, String.join("\n\n", entries));
        job.getAgentOutputs().put(name(), srt.toString());
    }
    private String time(double seconds) {
        int millis = (int)(seconds * 1000);
        int h = millis / 3600000, m = (millis / 60000) % 60, s = (millis / 1000) % 60;
        return String.format("%02d:%02d:%02d,%03d", h, m, s, millis % 1000);
    }
}
