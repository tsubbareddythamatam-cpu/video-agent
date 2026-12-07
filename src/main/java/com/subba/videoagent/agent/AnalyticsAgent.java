package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoAnalytics;
import com.subba.videoagent.model.VideoJob;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * AGENT — ANALYTICS (Phase 3)
 * The store of every published video: url, platform, title and hand-entered
 * stats (views / likes / comments). Persisted to work/analytics.json and
 * reloaded at startup, so the record survives restarts.
 *
 * API: POST /api/analytics/videos, GET /api/analytics/videos,
 *      PUT /api/analytics/videos/{id}/stats.
 * LearningAgent reads this store; ABTestAgent winners land here too.
 */
@Service
public class AnalyticsAgent implements Agent {

    private final Path storeFile;
    private final ObjectMapper json = new ObjectMapper();
    private final List<VideoAnalytics> videos = new ArrayList<>();

    public AnalyticsAgent(@Value("${video-agent.work-dir}") String workDir) throws IOException {
        Path dir = Path.of(workDir);
        Files.createDirectories(dir);
        this.storeFile = dir.resolve("analytics.json");
        load();
    }

    @Override
    public String name() { return "AnalyticsAgent"; }

    /** Records a freshly published video. Returns the stored entry (with its new id). */
    public synchronized VideoAnalytics record(String url, String platform, String title, String jobId) {
        if (url == null || url.isBlank()) throw new IllegalArgumentException("url is required");
        if (platform == null || platform.isBlank()) throw new IllegalArgumentException("platform is required");
        VideoAnalytics v = new VideoAnalytics();
        v.setId(UUID.randomUUID().toString());
        v.setJobId(jobId);
        v.setUrl(url.strip());
        v.setPlatform(platform.strip().toLowerCase());
        v.setTitle(title);
        videos.add(v);
        save();
        return v;
    }

    /** All recorded videos, oldest first. */
    public synchronized List<VideoAnalytics> list() {
        return List.copyOf(videos);
    }

    /** Updates only the stat fields that are non-null. */
    public synchronized VideoAnalytics updateStats(String id, Long views, Long likes, Long comments) {
        VideoAnalytics v = find(id);
        if (views != null) v.setViews(views);
        if (likes != null) v.setLikes(likes);
        if (comments != null) v.setComments(comments);
        save();
        return v;
    }

    /** Records the A/B winner on the analytics entry of a pipeline job, if one exists. */
    public synchronized void setAbWinnerForJob(String jobId, String winner) {
        videos.stream()
                .filter(v -> jobId != null && jobId.equals(v.getJobId()))
                .findFirst()
                .ifPresent(v -> { v.setAbWinner(winner); save(); });
    }

    private VideoAnalytics find(String id) {
        return videos.stream()
                .filter(v -> v.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown analytics id: " + id));
    }

    private void load() {
        if (!Files.exists(storeFile)) return;
        try {
            videos.addAll(json.readValue(storeFile.toFile(), new TypeReference<List<VideoAnalytics>>() {}));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read analytics store " + storeFile, e);
        }
    }

    private void save() {
        try {
            json.writerWithDefaultPrettyPrinter().writeValue(storeFile.toFile(), videos);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write analytics store " + storeFile, e);
        }
    }

    @Override
    public void run(VideoJob job) {
        // Store agent: driven by the analytics REST API. run() is a no-op probe.
    }
}
