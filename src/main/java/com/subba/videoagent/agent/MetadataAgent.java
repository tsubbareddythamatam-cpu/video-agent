package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * AGENT 6 — METADATA
 * Writes the YouTube title, description and exactly 10 tags, and picks the
 * best thumbnail frame (the divine reveal moment) with ffmpeg.
 * Metadata must describe what is ACTUALLY in the video — the QC report is
 * passed in so the title matches the real content.
 */
@Service
public class MetadataAgent implements Agent {

    private final ChatClient chat;

    public MetadataAgent(ChatClient.Builder builder) {
        this.chat = builder.build();
    }

    @Override
    public String name() { return "MetadataAgent"; }

    @Override
    public void run(VideoJob job) throws IOException, InterruptedException {
        String out = chat.prompt()
                .system("""
                        You write YouTube Shorts metadata for a Telugu devotional channel.
                        Reply in EXACTLY this format, nothing else:
                        TITLE: <one line, mix of English + Telugu script, with one emoji and #shorts at the end>
                        DESCRIPTION: <2-3 lines, English + Telugu script, ends with Har Har Mahadev / Jai Shri Ram as suitable>
                        TAGS: <exactly 10 tags, comma separated, no # symbol>
                        Base everything on the script and QC report given — describe only what is in the video.
                        """)
                .user("Script:\n" + job.getScript() + "\n\nQC report:\n" + job.getQcReport())
                .call()
                .content();

        for (String line : out.split("\\R")) {
            if (line.startsWith("TITLE:")) job.setTitle(line.substring(6).trim());
            else if (line.startsWith("DESCRIPTION:")) job.setDescription(line.substring(12).trim());
            else if (line.startsWith("TAGS:")) job.setTags(line.substring(5).trim());
        }

        // Thumbnail = frame at 8s (usually the reveal). Adjust per video if needed.
        Path thumb = Files.createTempFile("thumb-", ".jpg");
        Process p = new ProcessBuilder("ffmpeg", "-y", "-v", "error",
                "-ss", "8", "-i", job.getVideoFile().toString(),
                "-frames:v", "1", "-q:v", "2", thumb.toString()).start();
        if (p.waitFor() == 0) job.setThumbnailFile(thumb);

        job.setStatus(VideoJob.Status.METADATA_READY);
    }
}
