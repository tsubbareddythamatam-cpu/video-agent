package com.subba.videoagent.agent;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.client.http.InputStreamContent;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.youtube.YouTube;
import com.google.api.services.youtube.model.Video;
import com.google.api.services.youtube.model.VideoSnippet;
import com.google.api.services.youtube.model.VideoStatus;
import com.subba.videoagent.model.VideoJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.awt.Desktop;
import java.io.FileReader;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * AGENT 9 — POSTING
 * Posts the finished Short to YouTube and Instagram.
 *
 * YOUTUBE: wired with the YouTube Data API v3 (uploadToYouTube()).
 *   1. Google Cloud Console -> enable "YouTube Data API v3"
 *   2. Create OAuth client (Desktop app) -> download client_secrets.json
 *      into the project root (see video-agent.youtube.client-secrets).
 *   3. First run opens a browser once for channel sign-in; the token is
 *      cached in work/tokens/ so later runs post without signing in again.
 *
 * INSTAGRAM: Meta Graph API (Reels) with a long-lived token for @Subbu_t_naany.
 *   Reels posting needs a public URL for the video, so the flow is:
 *   upload video to a public link -> POST /{ig-user-id}/media (REELS)
 *   -> POST /{ig-user-id}/media_publish.
 *
 * SAFETY: this agent only runs on an APPROVED job (PipelineService enforces
 * the approval gate) — QC PASS + copyright check + human OK all come first.
 */
@Service
public class PostingAgent implements Agent {

    private static final Logger log = LoggerFactory.getLogger(PostingAgent.class);
    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();
    private static final List<String> YOUTUBE_SCOPES =
            List.of("https://www.googleapis.com/auth/youtube.upload");

    private final String instagramToken;
    private final String instagramUserId;
    private final String youtubeClientSecrets;
    private final java.nio.file.Path tokenDir;

    public PostingAgent(@Value("${video-agent.instagram.access-token}") String instagramToken,
                        @Value("${video-agent.instagram.user-id}") String instagramUserId,
                        @Value("${video-agent.youtube.client-secrets:./client_secrets.json}") String youtubeClientSecrets,
                        @Value("${video-agent.work-dir}") String workDir) {
        this.instagramToken = instagramToken;
        this.instagramUserId = instagramUserId;
        this.youtubeClientSecrets = youtubeClientSecrets;
        this.tokenDir = java.nio.file.Path.of(workDir).resolve("tokens");
    }

    @Override
    public String name() { return "PostingAgent"; }

    @Override
    public void run(VideoJob job) {
        job.setYoutubeUrl(uploadToYouTube(job));
        job.setInstagramUrl(postToInstagram(job));
        job.setStatus(VideoJob.Status.POSTED);
    }

    /**
     * Uploads the finished clip to the Aaradhya Telugu Channel and returns
     * the Shorts URL. First run needs a one-time browser sign-in; the OAuth
     * token is then cached in work/tokens/ for later runs.
     */
    private String uploadToYouTube(VideoJob job) {
        try {
            YouTube youtube = buildYouTubeClient();

            VideoSnippet snippet = new VideoSnippet();
            snippet.setTitle(job.getTitle());
            snippet.setDescription(job.getDescription());
            snippet.setCategoryId("24"); // Entertainment — Shorts
            if (job.getTags() != null && !job.getTags().isBlank()) {
                snippet.setTags(Arrays.stream(job.getTags().split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .collect(Collectors.toList()));
            }

            VideoStatus status = new VideoStatus();
            status.setPrivacyStatus("public");
            status.setSelfDeclaredMadeForKids(false);

            Video video = new Video();
            video.setSnippet(snippet);
            video.setStatus(status);

            InputStreamContent mediaContent = new InputStreamContent(
                    "video/mp4", Files.newInputStream(job.getVideoFile()));
            mediaContent.setLength(Files.size(job.getVideoFile()));

            YouTube.Videos.Insert insert = youtube.videos()
                    .insert(List.of("snippet,status"), video, mediaContent);
            // Resumable upload (safer than one-shot for large clips).
            insert.getMediaHttpUploader().setDirectUploadEnabled(false);

            Video uploaded = insert.execute();
            String videoId = uploaded.getId();
            log.info("YouTube upload done, videoId={}", videoId);

            // Thumbnail is best-effort: a thumbnail failure must not
            // fail an upload that is already live.
            if (job.getThumbnailFile() != null && Files.exists(job.getThumbnailFile())) {
                try {
                    InputStreamContent thumb = new InputStreamContent(
                            "image/jpeg", Files.newInputStream(job.getThumbnailFile()));
                    youtube.thumbnails().set(videoId, thumb).execute();
                    log.info("YouTube thumbnail set for {}", videoId);
                } catch (GoogleJsonResponseException e) {
                    log.warn("Thumbnail upload failed for {} (video is still live): {}",
                            videoId, e.getDetails() != null ? e.getDetails().getMessage() : e.getMessage());
                }
            }

            return "https://youtube.com/shorts/" + videoId;
        } catch (IOException | GeneralSecurityException e) {
            throw new RuntimeException(
                    "YouTube upload failed — check client_secrets.json and the cached token in "
                            + tokenDir + ": " + e.getMessage(), e);
        }
    }

    /** Builds the YouTube client, signing in once in the browser if needed. */
    private YouTube buildYouTubeClient() throws IOException, GeneralSecurityException {
        if (!Files.exists(java.nio.file.Path.of(youtubeClientSecrets))) {
            throw new IllegalStateException(
                    "YouTube client_secrets.json not found at '" + youtubeClientSecrets + "'. "
                    + "In Google Cloud Console: enable the YouTube Data API v3, create an OAuth "
                    + "client ID of type 'Desktop app', download the JSON, and save it at that path "
                    + "(or point YOUTUBE_CLIENT_SECRETS at it). See README step 4.");
        }
        NetHttpTransport httpTransport = GoogleNetHttpTransport.newTrustedTransport();

        GoogleClientSecrets clientSecrets = GoogleClientSecrets.load(
                JSON_FACTORY, new FileReader(youtubeClientSecrets));

        Files.createDirectories(tokenDir);
        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                httpTransport, JSON_FACTORY, clientSecrets, YOUTUBE_SCOPES)
                .setDataStoreFactory(new FileDataStoreFactory(tokenDir.toFile()))
                .setAccessType("offline")
                .build();

        Credential credential = flow.loadCredential("user");
        if (credential == null) {
            LocalServerReceiver receiver = new LocalServerReceiver.Builder().setPort(8888).build();
            try {
                String redirectUri = receiver.getRedirectUri();
                String authUrl = flow.newAuthorizationUrl()
                        .setRedirectUri(redirectUri)
                        .build();
                log.info("First YouTube sign-in — open this URL in your browser: {}", authUrl);
                try {
                    if (Desktop.isDesktopSupported()) {
                        Desktop.getDesktop().browse(new URI(authUrl));
                    }
                } catch (Exception ignored) {
                    // Browser open is a convenience only; the URL is logged above.
                }
                String code = receiver.waitForCode();
                credential = flow.createAndStoreCredential(
                        flow.newTokenRequest(code).setRedirectUri(redirectUri).execute(), "user");
                log.info("YouTube sign-in done — token cached in {} for later runs.", tokenDir);
            } finally {
                receiver.stop();
            }
        }
        return new YouTube.Builder(httpTransport, JSON_FACTORY, credential)
                .setApplicationName("video-agent")
                .build();
    }

    private String postToInstagram(VideoJob job) {
        if (instagramToken == null || instagramToken.isBlank()) {
            throw new IllegalStateException("INSTAGRAM_ACCESS_TOKEN is not set — see README Setup.");
        }
        RestClient http = RestClient.create();
        // Step 1: create a REELS media container (video must be at a public URL).
        Map<?, ?> container = http.post()
                .uri("https://graph.facebook.com/v21.0/{id}/media", instagramUserId)
                .body(Map.of(
                        "media_type", "REELS",
                        "video_url", "<PUBLIC_URL_OF_" + job.getVideoFile().getFileName() + ">",
                        "caption", job.getTitle() + "\n\n" + job.getDescription(),
                        "access_token", instagramToken))
                .retrieve()
                .body(Map.class);
        String creationId = String.valueOf(container.get("id"));

        // Step 2: publish the container.
        Map<?, ?> published = http.post()
                .uri("https://graph.facebook.com/v21.0/{id}/media_publish", instagramUserId)
                .body(Map.of("creation_id", creationId, "access_token", instagramToken))
                .retrieve()
                .body(Map.class);
        return "https://www.instagram.com/reel/" + published.get("id") + "/";
    }
}
