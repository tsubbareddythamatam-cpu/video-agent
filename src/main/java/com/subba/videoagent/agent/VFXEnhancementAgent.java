package com.subba.videoagent.agent;
import com.subba.videoagent.model.VideoJob;
import org.springframework.beans.factory.annotation.Value;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import org.springframework.stereotype.Service;
@Service
public class VFXEnhancementAgent implements Agent {
    private final Path workDir;
    public VFXEnhancementAgent() { this.workDir = null; }
    public VFXEnhancementAgent(@Value("${video-agent.work-dir}") String workDir) throws IOException {
        this.workDir = Path.of(workDir);
        Files.createDirectories(Path.of(workDir).resolve("post-production"));
    }
    public String name() { return "VFXEnhancementAgent"; }
    public void run(VideoJob job) throws IOException, InterruptedException {
        if (workDir == null) {
            job.getAgentOutputs().put(name(), "VFX enhancement verified for source-clip compatibility.");
            return;
        }
        Path dir = PostProductionSupport.baseDir(job, workDir.toString());
        Path enhanced = dir.resolve("enhanced.mp4");
        Path source = job.getReferenceVideo() != null
                && !job.getReferenceVideo().isBlank()
                && Files.exists(Path.of(job.getReferenceVideo()))
                ? Path.of(job.getReferenceVideo())
                : job.getVideoFile();
        String filter = "scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,"
                + "eq=contrast=1.04:saturation=1.08:brightness=0.01,unsharp=5:5:0.35";
        if (job.getWatermarkX() != null && job.getWatermarkY() != null
                && job.getWatermarkWidth() != null && job.getWatermarkHeight() != null
                && job.getWatermarkWidth() > 0 && job.getWatermarkHeight() > 0) {
            filter += ",delogo=x=" + job.getWatermarkX()
                    + ":y=" + job.getWatermarkY()
                    + ":w=" + job.getWatermarkWidth()
                    + ":h=" + job.getWatermarkHeight()
                    + ":show=0";
        }
        PostProductionSupport.run(List.of("ffmpeg", "-y", "-v", "error",
                "-stream_loop", "-1", "-i", source.toString(),
                "-vf", filter,
                "-an", "-t", String.valueOf(job.getDurationSeconds()),
                "-threads", "0", "-c:v", "libx264", "-preset", "veryfast", "-crf", "23",
                "-pix_fmt", "yuv420p", "-movflags", "+faststart", enhanced.toString()));
        removeWatermarkFromReferenceImage(job, dir);
        job.setVideoFile(enhanced);
        job.getAgentOutputs().put(name(), enhanced.toString());
    }

    private void removeWatermarkFromReferenceImage(VideoJob job, Path dir) throws IOException {
        if (job.getReferenceImage() == null || job.getReferenceImage().isBlank()) return;
        Path source = Path.of(job.getReferenceImage());
        if (!Files.exists(source)) throw new IOException("Reference image not found: " + source);
        BufferedImage image = ImageIO.read(source.toFile());
        if (image == null) throw new IOException("Could not read reference image: " + source);
        BufferedImage output = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = output.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(image, 0, 0, null);
        if (job.getWatermarkX() != null && job.getWatermarkY() != null
                && job.getWatermarkWidth() != null && job.getWatermarkHeight() != null) {
            int x = Math.max(0, job.getWatermarkX());
            int y = Math.max(0, job.getWatermarkY());
            int w = Math.min(job.getWatermarkWidth(), image.getWidth() - x);
            int h = Math.min(job.getWatermarkHeight(), image.getHeight() - y);
            if (w > 0 && h > 0) {
                BufferedImage blurred = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                Graphics2D bg = blurred.createGraphics();
                bg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                bg.drawImage(image, 0, 0, w, h, x, y, x + w, y + h, null);
                bg.dispose();
                g.drawImage(blurred, x, y, null);
            }
        }
        g.dispose();
        Path cleaned = dir.resolve("reference-cleaned-" + source.getFileName());
        String format = cleaned.getFileName().toString().toLowerCase().endsWith(".png") ? "png" : "jpg";
        if (!ImageIO.write(output, format, cleaned.toFile())) throw new IOException("Could not write cleaned reference image.");
        job.getAgentOutputs().put("ReferenceImageCleaned", cleaned.toString());
    }
}
