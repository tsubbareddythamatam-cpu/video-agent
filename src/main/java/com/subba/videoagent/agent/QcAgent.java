package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.content.Media;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * AGENT 4 — QC
 * Extracts 3 frames with ffmpeg and asks the vision model to verify the
 * channel rules before anything is posted:
 *   - no nose ring on male deities
 *   - Shiva's third eye = soft golden light only, never fire
 *   - sharp image, correct character, no stray text/watermark
 * FAIL = pipeline stops. Nothing is posted without QC PASS.
 */
@Service
public class QcAgent implements Agent {

    private final ChatClient chat;
    private final String forbidden;

    public QcAgent(ChatClient.Builder builder,
                   @Value("${video-agent.qc.forbidden}") String forbidden) {
        this.chat = builder.build();
        this.forbidden = forbidden;
    }

    @Override
    public String name() { return "QcAgent"; }

    @Override
    public void run(VideoJob job) throws IOException, InterruptedException {
        List<Path> frames = extractFrames(job.getVideoFile());
        List<Media> media = new ArrayList<>();
        for (Path f : frames) {
            media.add(new Media(MimeTypeUtils.IMAGE_JPEG, new FileSystemResource(f)));
        }

        String verdict = chat.prompt()
                .system("""
                        You are a strict QC inspector for devotional Shorts.
                        Check every frame. Reply with exactly:
                        Line 1: PASS or FAIL
                        Line 2 onwards: short reasons.
                        FAIL if you see any of these forbidden items: """ + forbidden)
                .user(u -> u.text("Inspect these frames from the video and give your verdict.")
                            .media(media.toArray(new Media[0])))
                .call()
                .content();

        job.setQcReport(verdict);
        boolean pass = verdict != null && verdict.strip().toUpperCase().startsWith("PASS");
        job.setStatus(pass ? VideoJob.Status.QC_PASSED : VideoJob.Status.QC_FAILED);
    }

    private List<Path> extractFrames(Path video) throws IOException, InterruptedException {
        Path dir = Files.createTempDirectory("qc-frames");
        List<Path> frames = new ArrayList<>();
        // Frames at 1s, middle-ish 5s, and 9s of a ~10s clip.
        int[] times = {1, 5, 9};
        for (int t : times) {
            Path out = dir.resolve("frame-" + t + ".jpg");
            Process p = new ProcessBuilder("ffmpeg", "-y", "-v", "error",
                    "-ss", String.valueOf(t), "-i", video.toString(),
                    "-frames:v", "1", "-q:v", "3", out.toString()).start();
            if (p.waitFor() == 0 && Files.exists(out)) frames.add(out);
        }
        if (frames.isEmpty()) throw new IOException("ffmpeg could not extract frames from " + video);
        return frames;
    }
}
