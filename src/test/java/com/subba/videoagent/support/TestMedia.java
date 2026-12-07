package com.subba.videoagent.support;

import org.junit.jupiter.api.Assumptions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Creates a REAL tiny video with ffmpeg (the app's documented prerequisite),
 * so QcAgent / MetadataAgent frame extraction runs for real.
 * Tests using this are skipped (not failed) when ffmpeg is absent.
 */
public final class TestMedia {

    private TestMedia() {}

    /** A 10-second 720x1280 test-pattern clip at {@code target}. */
    public static Path createClip(Path target) throws IOException, InterruptedException {
        Files.createDirectories(target.getParent());
        Process p = new ProcessBuilder("ffmpeg", "-y", "-v", "error",
                "-f", "lavfi", "-i", "testsrc=duration=10:size=720x1280:rate=10",
                "-pix_fmt", "yuv420p", target.toString()).start();
        boolean done = p.waitFor(60, TimeUnit.SECONDS);
        Assumptions.assumeTrue(done && p.exitValue() == 0 && Files.exists(target),
                "ffmpeg is required for frame-extraction tests");
        return target;
    }

    /** True when an ffmpeg binary answers at all. */
    public static boolean ffmpegAvailable() {
        try {
            Process p = new ProcessBuilder("ffmpeg", "-version").start();
            return p.waitFor(10, TimeUnit.SECONDS) && p.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }
}
