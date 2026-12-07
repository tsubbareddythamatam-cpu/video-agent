package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * AGENT — REPURPOSE (Phase 3)
 * Squeezes more value out of a finished script: one YouTube community-post
 * text plus 3 fresh hook lines (usable as pinned comment, community poll
 * opener, or the next Short's opening line). Output is saved to
 * work/repurpose/<jobId>.md and returned to the caller.
 *
 * Triggered on demand: POST /api/pipeline/{id}/repurpose.
 */
@Service
public class RepurposeAgent implements Agent {

    private final ProviderManagerService providers;
    private final Path repurposeDir;

    public RepurposeAgent(ProviderManagerService providers,
                          @Value("${video-agent.work-dir}") String workDir) throws IOException {
        this.providers = providers;
        this.repurposeDir = Path.of(workDir).resolve("repurpose");
        Files.createDirectories(repurposeDir);
    }

    @Override
    public String name() { return "RepurposeAgent"; }

    /** Generates the repurpose pack, saves it, and returns its content. */
    public String repurpose(VideoJob job) {
        if (job.getScript() == null || job.getScript().isBlank()) {
            throw new IllegalStateException("Job has no script yet — repurpose after the SCRIPT stage.");
        }
        String content = providers.chat("""
                You create follow-up content for a Telugu devotional Shorts channel
                (Aaradhya Telugu Channel). From the script given, produce:
                COMMUNITY POST: <3-4 lines, warm devotional tone, Telugu script +
                a little English, ends with a question to viewers and one emoji>
                HOOK 1: <one punchy opening line, Telugu script>
                HOOK 2: <one punchy opening line, Telugu script>
                HOOK 3: <one punchy opening line, Telugu script>
                Reply in exactly that format, nothing else.
                """,
                "Title: " + job.getTitle() + "\n\nScript:\n" + job.getScript());

        String fileName = (job.getId() != null ? job.getId() : "job") + ".md";
        Path file = repurposeDir.resolve(fileName);
        String doc = "# Repurpose pack — " + job.getTopic() + "\n\n" + content + "\n";
        try {
            Files.writeString(file, doc);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not save repurpose pack " + file, e);
        }
        return doc;
    }

    /** Path of the saved pack for a job (may not exist yet). */
    public Path packFile(String jobId) {
        return repurposeDir.resolve(jobId + ".md");
    }

    @Override
    public void run(VideoJob job) {
        repurpose(job);
    }
}
