
package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import com.subba.videoagent.provider.FreeMediaProviderService;
import com.subba.videoagent.provider.FreeQuotaExhaustedException;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * AGENT 3 — VIDEO
 * Two modes:
 *
 *  A) MANUAL FLOW (free, current default): saves the prompt to work/prompts/,
 *     you paste it into Google Flow (flow.google) or YouTube Create, download
 *     the clip into work/inbox/, and this agent picks it up. Free tier =
 *     50 credits/day, one ~8s clip = 10 credits. Sign-in needs your phone tap.
 *
 *  B) VEO API (fully automatic, paid): call Google's Veo API with the same
 *     prompt. Implement generateWithVeoApi() when you are ready to pay per clip.
 *
 * This class implements mode A and leaves a clear hook for mode B.
 */
@Service
public class VideoAgent implements Agent {

    private final Path workDir;
    private final FreeMediaProviderService freeMedia;

    public VideoAgent(@Value("${video-agent.work-dir}") String workDir) throws IOException {
        this(workDir, null);
    }

    @Autowired
    public VideoAgent(@Value("${video-agent.work-dir}") String workDir,
                      FreeMediaProviderService freeMedia) throws IOException {
        this.workDir = Path.of(workDir);
        this.freeMedia = freeMedia;
        Files.createDirectories(this.workDir.resolve("prompts"));
        Files.createDirectories(this.workDir.resolve("inbox"));
    }

    @Override
    public String name() { return "VideoAgent"; }

    @Override
    public void run(VideoJob job) throws IOException {
        // Save the prompt so it can be pasted into Flow / Create.
        String fileName = job.getTopic().replaceAll("[^a-zA-Z0-9]+", "-").toLowerCase() + "-prompt.txt";
        Path promptFile = workDir.resolve("prompts").resolve(fileName);
        Files.writeString(promptFile, job.getVideoPrompt());

        // Mode A: look for the clip the user generated and dropped in inbox/.
        // Expected name: same base name as the prompt, .mp4 extension.
        String base = fileName.replace("-prompt.txt", "");
        Path clip = workDir.resolve("inbox").resolve(base + ".mp4");
        if (Files.exists(clip)) {
            job.setVideoFile(clip);
            job.setStatus(VideoJob.Status.VIDEO_READY);
            return;
        }
        if (freeMedia != null) {
            try {
                Path generated = workDir.resolve("inbox").resolve(base + "-free.mp4");
                freeMedia.generateImageAndVideo(job.getVideoPrompt(), generated);
                job.setVideoFile(generated);
                job.setStatus(VideoJob.Status.VIDEO_READY);
                return;
            } catch (Exception e) {
                if (e instanceof FreeQuotaExhaustedException quotaError) throw quotaError;
                throw new IllegalStateException("Free providers unavailable. Prompt saved to "
                        + promptFile + ": " + e.getMessage());
            }
        }
        throw new IllegalStateException(
                "Prompt saved to " + promptFile + ". Add the clip as work/inbox/" + base + ".mp4 "
                + "or configure OLLAMA, HUGGINGFACE_FREE_TOKEN, "
                + "MUSE_FREE_API_URL, COMFYUI_BASE_URL or add the clip to work/inbox/, "
                + "then POST /api/pipeline/{resume}.");
    }

    // TODO Mode B: POST the prompt to the Veo API (generativelanguage.googleapis.com)
    // with your Gemini API key, poll the operation, download the mp4, set job.setVideoFile(...).
}
