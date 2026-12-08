package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;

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

        // Thumbnail = frame near the reveal for the requested duration.
        Path thumb = Files.createTempFile("thumb-", ".jpg");
        int seekSeconds = Math.max(1, (int)(job.getDurationSeconds() * 0.8));
        Process p = new ProcessBuilder("ffmpeg", "-y", "-v", "error",
                "-ss", String.valueOf(seekSeconds), "-i", job.getVideoFile().toString(),
                "-frames:v", "1", "-q:v", "2", thumb.toString()).start();
        if (p.waitFor() == 0) {
            String text = job.getThumbnailTextVariants().isEmpty()
                    ? job.getTitle()
                    : job.getThumbnailTextVariants().get(0);
            Path composed = composeThumbnail(thumb, text);
            job.setThumbnailFile(composed);
        }

        job.setStatus(VideoJob.Status.METADATA_READY);
    }

    /** Draws a high-contrast thumbnail title with a text shadow and no external assets. */
    public void renderThumbnailVariants(VideoJob job) throws IOException {
        Path source = job.getThumbnailFile();
        if (source == null || !Files.exists(source)) return;
        List<String> variants = job.getThumbnailTextVariants();
        if (variants.isEmpty()) return;
        for (int i = 0; i < variants.size(); i++) {
            Path rendered = composeThumbnail(source, variants.get(i), i + 1);
            job.getAgentOutputs().put("ThumbnailTextVariant-" + (i + 1), rendered.toString());
        }
    }

    private Path composeThumbnail(Path source, String text) throws IOException {
        return composeThumbnail(source, text, 0);
    }

    private Path composeThumbnail(Path source, String text, int variant) throws IOException {
        BufferedImage image = ImageIO.read(source.toFile());
        if (image == null) throw new IOException("Could not read thumbnail frame " + source);
        if (variant > 0 && image.getWidth() > 1080) {
            BufferedImage scaled = new BufferedImage(1080, 1920, BufferedImage.TYPE_INT_RGB);
            Graphics2D scale = scaled.createGraphics();
            scale.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            scale.drawImage(image, 0, 0, 1080, 1920, null);
            scale.dispose();
            image = scaled;
        }

        BufferedImage output = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = output.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.drawImage(image, 0, 0, null);

        g.setFont(new Font("Arial", Font.BOLD, Math.max(54, image.getWidth() / 12)));
        g.setPaint(new GradientPaint(0, 0, new Color(0, 0, 0, 150),
                0, image.getHeight(), new Color(0, 0, 0, 210)));
        int panelHeight = Math.min(image.getHeight() / 3, 420);
        g.fillRect(0, image.getHeight() - panelHeight, image.getWidth(), panelHeight);

        FontMetrics fm = g.getFontMetrics();
        List<String> lines = wrapText(text == null || text.isBlank() ? "VIDEO" : text, fm,
                image.getWidth() - 120);
        int lineHeight = fm.getHeight();
        int y = image.getHeight() - 55 - (lines.size() * lineHeight);
        for (String line : lines) {
            int x = (image.getWidth() - fm.stringWidth(line)) / 2;
            g.setColor(new Color(0, 0, 0, 220));
            g.drawString(line, x + 5, y + 5);
            g.setColor(Color.WHITE);
            g.drawString(line, x, y);
            y += lineHeight;
        }
        g.dispose();

        String suffix = variant > 0 ? "-variant-" + variant : "-text";
        Path target = source.resolveSibling(source.getFileName().toString().replace(".jpg", suffix + ".jpg"));
        ImageIO.write(output, "jpg", target.toFile());
        return target;
    }

    private List<String> wrapText(String text, FontMetrics fm, int maxWidth) {
        java.util.ArrayList<String> lines = new java.util.ArrayList<>();
        String[] words = text.strip().split("\\s+");
        StringBuilder line = new StringBuilder();
        for (String word : words) {
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (fm.stringWidth(candidate) > maxWidth && line.length() > 0) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (line.length() > 0) lines.add(line.toString());
        return lines;
    }
}
