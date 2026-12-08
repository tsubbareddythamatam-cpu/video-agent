package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import org.springframework.beans.factory.annotation.Value;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.springframework.stereotype.Service;
@Service
public class FinalVideoComposerAgent implements Agent {
    private final Path workDir;
    public FinalVideoComposerAgent() { this.workDir = null; }
    public FinalVideoComposerAgent(@Value("${video-agent.work-dir}") String workDir) throws IOException {
        this.workDir = Path.of(workDir);
        Files.createDirectories(Path.of(workDir).resolve("post-production"));
    }
    public String name() { return "FinalVideoComposerAgent"; }
    public void run(VideoJob job) throws IOException, InterruptedException {
        if (workDir == null) {
            job.getAgentOutputs().put(name(), "Final composition metadata prepared.");
            return;
        }
        Path dir = PostProductionSupport.baseDir(job, workDir.toString());
        Path finalVideo = dir.resolve("final.mp4");
        String voice = job.getAgentOutputs().getOrDefault("VoiceGenerationAgent", "");
        String music = job.getAgentOutputs().getOrDefault("MusicGenerationAgent", "");
        String srt = job.getAgentOutputs().getOrDefault("SubtitleGenerationAgent", "");
        ProcessBuilder pb = new ProcessBuilder("ffmpeg", "-y", "-v", "error",
                "-stream_loop", "-1", "-i", job.getVideoFile().toString());
        boolean hasVoice = voice.startsWith(dir.toString()) && Files.exists(Path.of(voice));
        boolean hasMusic = music.startsWith(dir.toString()) && Files.exists(Path.of(music));
        if (hasVoice) pb.command().addAll(List.of("-i", voice));
        if (hasMusic) pb.command().addAll(List.of("-i", music));

        List<String> filter = new java.util.ArrayList<>();
        String audioMap = null;
        if (hasVoice && hasMusic) {
            filter.add("[1:a]volume=1.0[voice]");
            filter.add("[2:a]volume=0.08[music]");
            filter.add("[voice][music]amix=inputs=2:duration=first:dropout_transition=2[a]");
            audioMap = "[a]";
        } else if (hasVoice) {
            filter.add("[1:a]volume=1.0[voice]");
            audioMap = "[voice]";
        } else if (hasMusic) {
            filter.add("[1:a]volume=0.12[music]");
            audioMap = "[music]";
        }
        String vf = "scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,"
                + "format=yuv420p";
        if (srt.startsWith(dir.toString()) && Files.exists(Path.of(srt))) {
            String subtitlePath = srt.toString().replace("\\", "/").replace(":", "\\:");
            vf += ",subtitles='filename=" + subtitlePath + ":original_size=1080x1920'";
        }
        if (!filter.isEmpty()) pb.command().add("-filter_complex");
        if (!filter.isEmpty()) pb.command().add(String.join(";", filter));
        pb.command().addAll(List.of("-vf", vf, "-map", "0:v:0"));
        if (audioMap != null) pb.command().addAll(List.of("-map", audioMap));
        else pb.command().addAll(List.of("-an"));
        pb.command().addAll(List.of("-t", String.valueOf(job.getDurationSeconds()),
                "-threads", "0", "-c:v", "libx264", "-preset", "veryfast", "-crf", "23",
                "-pix_fmt", "yuv420p", "-movflags", "+faststart", finalVideo.toString()));
        PostProductionSupport.run(pb.command());
        job.setVideoFile(finalVideo);
        job.getAgentOutputs().put(name(), finalVideo.toString());
    }
}
