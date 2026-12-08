package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AGENT — NOTIFICATION (Phase 3)
 * Tells the owner when a job needs him or is done:
 *   - WAITING_APPROVAL: "a video is ready for your approval"
 *   - POSTED:           "your video is live" (+ URLs)
 *
 * Every notification is appended to work/notifications.log. If
 * video-agent.notify.webhook-url is set, the same message is also POSTed
 * there as JSON (point it at a Telegram/WhatsApp bridge, ntfy, etc.).
 * A failed webhook NEVER breaks the pipeline — it is logged and forgotten.
 */
@Service
public class NotificationAgent implements Agent {

    private static final Logger log = LoggerFactory.getLogger(NotificationAgent.class);
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path logFile;
    private final String webhookUrl;

    public NotificationAgent(@Value("${video-agent.work-dir}") String workDir,
                             @Value("${video-agent.notify.webhook-url:}") String webhookUrl) throws IOException {
        Path dir = Path.of(workDir);
        Files.createDirectories(dir);
        this.logFile = dir.resolve("notifications.log");
        this.webhookUrl = webhookUrl == null ? "" : webhookUrl.strip();
    }

    @Override
    public String name() { return "NotificationAgent"; }

    /** Record + optionally forward one notification about a job. */
    public void notify(VideoJob job, String event) {
        String line = TS.format(LocalDateTime.now()) + " | " + event
                + " | job=" + job.getId()
                + " | topic=" + job.getTopic()
                + " | status=" + job.getStatus()
                + (job.getError() != null ? " | error=" + job.getError() : "")
                + (job.getQuotaRetryAt() != null ? " | retryAt=" + job.getQuotaRetryAt() : "")
                + (job.getTitle() != null ? " | title=" + job.getTitle() : "")
                + (job.getYoutubeUrl() != null ? " | youtube=" + job.getYoutubeUrl() : "")
                + (job.getInstagramUrl() != null ? " | instagram=" + job.getInstagramUrl() : "");
        try {
            Files.writeString(logFile, line + "\n",
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            log.warn("Could not write notifications log: {}", e.getMessage());
        }
        log.info("NOTIFY {} — {}", event, line);
        sendWebhook(job, event, line);
    }

    private void sendWebhook(VideoJob job, String event, String text) {
        if (webhookUrl.isBlank()) return;
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("event", event);
            body.put("jobId", job.getId());
            body.put("topic", job.getTopic());
            body.put("status", job.getStatus().name());
            body.put("error", job.getError());
            body.put("quotaRetryAt", job.getQuotaRetryAt());
            body.put("title", job.getTitle());
            body.put("youtubeUrl", job.getYoutubeUrl());
            body.put("instagramUrl", job.getInstagramUrl());
            body.put("text", text);
            RestClient.create().post()
                    .uri(webhookUrl)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException e) {
            log.warn("Notification webhook failed ({}): {}", webhookUrl, e.getMessage());
        }
    }

    @Override
    public void run(VideoJob job) {
        notify(job, "STATUS_" + job.getStatus().name());
    }
}
