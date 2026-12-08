package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

final class PostProductionSupport {
    private PostProductionSupport() {}

    static Path workDir(VideoJob job, @SuppressWarnings("unused") String configured) {
        return null;
    }

    static Path baseDir(VideoJob job, String workDir) throws IOException {
        Path dir = Path.of(workDir).resolve("post-production").resolve(job.getId());
        Files.createDirectories(dir);
        return dir;
    }

    static String slug(VideoJob job) {
        return (job.getTopic() == null ? "video" : job.getTopic())
                .replaceAll("[^a-zA-Z0-9]+", "-").replaceAll("^-|-$", "").toLowerCase();
    }

    static int run(List<String> command) throws IOException, InterruptedException {
        Process p = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .start();
        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) output.append(line).append('\n');
        }
        int exit = p.waitFor();
        if (exit != 0) throw new IOException("Command failed (" + exit + "): "
                + String.join(" ", command) + "\n" + output);
        return exit;
    }

    static void requireFfmpeg() throws IOException, InterruptedException {
        run(List.of("ffmpeg", "-version"));
    }

    static void copyIfMissing(Path source, Path destination) throws IOException {
        if (source == null || !Files.exists(source)) {
            throw new IOException("Required source file does not exist");
        }
        Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);
    }
}
