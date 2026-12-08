package com.subba.videoagent.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class FreeMediaProviderService {

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();
    private final ObjectMapper json = new ObjectMapper();
    private final String hfToken;
    private final String hfModel;
    private final String museUrl;
    private final String museToken;
    private final String comfyUrl;
    private final FreeQuotaService quota;

    public FreeMediaProviderService(
            @Value("${video-agent.providers.huggingface.free-token:}") String hfToken,
            @Value("${video-agent.providers.huggingface.model:stabilityai/stable-diffusion-xl-base-1.0}") String hfModel,
            @Value("${video-agent.providers.muse.free-url:}") String museUrl,
            @Value("${video-agent.providers.muse.free-token:}") String museToken,
            @Value("${video-agent.providers.comfyui.base-url:}") String comfyUrl,
            FreeQuotaService quota) {
        this.hfToken = hfToken;
        this.hfModel = hfModel;
        this.museUrl = museUrl;
        this.museToken = museToken;
        this.comfyUrl = comfyUrl;
        this.quota = quota;
    }

    public List<String> providerAvailability() {
        List<String> available = new ArrayList<>();
        if (nonBlank(museUrl)) available.add("muse");
        if (nonBlank(hfToken)) available.add("huggingface");
        available.add("pollinations");
        if (nonBlank(comfyUrl)) available.add("comfyui");
        return available;
    }

    public Path generateImageAndVideo(String prompt, Path output) throws Exception {
        List<String> failures = new ArrayList<>();
        List<String> availableProviders = providerAvailability();
        List<String> quotaBlockedProviders = new ArrayList<>();
        for (String provider : availableProviders) {
            int estimatedUnits = Math.max(1, prompt.length() / 4);
            if (quota != null && !quota.tryConsume(provider, estimatedUnits)) {
                quotaBlockedProviders.add(provider);
                continue;
            }
            try {
                byte[] image = generateImage(provider, prompt);
                if (image == null || image.length == 0) continue;
                Files.createDirectories(output.toAbsolutePath().getParent());
                Path imageFile = output.resolveSibling(output.getFileName().toString().replace(".mp4", "-source.jpg"));
                Files.write(imageFile, image);
                int exit = new ProcessBuilder(
                        "ffmpeg", "-y", "-v", "error",
                        "-loop", "1", "-i", imageFile.toString(),
                        "-vf", "scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,"
                                + "zoompan=z='min(zoom+0.0008,1.08)':d=300:s=1080x1920:fps=30",
                        "-t", "10", "-c:v", "libx264", "-preset", "veryfast", "-crf", "23",
                        "-pix_fmt", "yuv420p", "-movflags", "+faststart", "-threads", "0",
                        output.toString())
                        .redirectErrorStream(true)
                        .start()
                        .waitFor();
                if (exit == 0 && Files.size(output) > 0) return output;
                failures.add(provider + ": ffmpeg composition failed");
            } catch (Exception e) {
                failures.add(provider + ": " + e.getMessage());
                if (quota != null && isQuotaLimitError(e)) {
                    quota.markExhausted(provider);
                    quotaBlockedProviders.add(provider);
                }
            }
        }
        if (!availableProviders.isEmpty() && quotaBlockedProviders.size() == availableProviders.size()) {
            throw new FreeQuotaExhaustedException(
                    "All configured free media providers are exhausted. The job is checkpointed and will resume "
                            + "when quota refreshes. Providers: " + quotaBlockedProviders,
                    quota == null ? null : quota.nextReset(quotaBlockedProviders));
        }
        throw new IllegalStateException("No free media provider could generate a video. " + failures);
    }

    private boolean isQuotaLimitError(Exception error) {
        String message = error.getMessage() == null ? "" : error.getMessage().toLowerCase();
        return message.contains("quota") || message.contains("rate limit")
                || message.contains("ratelimit") || message.contains("resource_exhausted")
                || message.contains("429");
    }

    private byte[] generateImage(String provider, String prompt) throws Exception {
        return switch (provider) {
            case "pollinations" -> pollinations(prompt);
            case "huggingface" -> huggingFace(prompt);
            case "muse" -> muse(prompt);
            case "comfyui" -> comfyUi(prompt);
            default -> null;
        };
    }

    private byte[] pollinations(String prompt) throws Exception {
        String encoded = URLEncoder.encode(prompt, StandardCharsets.UTF_8);
        URI uri = URI.create("https://image.pollinations.ai/prompt/" + encoded
                + "?width=1080&height=1920&nologo=true&enhance=true");
        HttpResponse<byte[]> response = http.send(
                HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(120)).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Pollinations HTTP " + response.statusCode());
        }
        return response.body();
    }

    private byte[] huggingFace(String prompt) throws Exception {
        URI uri = URI.create("https://router.huggingface.co/hf-inference/models/" + hfModel);
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(180))
                .header("Authorization", "Bearer " + hfToken)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        json.writeValueAsString(Map.of("inputs", prompt))));
        HttpResponse<byte[]> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Hugging Face HTTP " + response.statusCode());
        }
        return response.body();
    }

    private byte[] muse(String prompt) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(museUrl))
                .timeout(Duration.ofSeconds(180))
                .header("Content-Type", "application/json");
        if (nonBlank(museToken)) builder.header("Authorization", "Bearer " + museToken);
        HttpResponse<byte[]> response = http.send(
                builder.POST(HttpRequest.BodyPublishers.ofString(
                        json.writeValueAsString(Map.of("prompt", prompt, "width", 1080, "height", 1920))))
                        .build(),
                HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Muse HTTP " + response.statusCode());
        }
        JsonNode root = json.readTree(response.body());
        String url = firstText(root, "outputUrl", "videoUrl", "imageUrl", "url");
        if (nonBlank(url)) {
            HttpResponse<byte[]> asset = http.send(
                    HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(180)).GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            return asset.body();
        }
        return response.body();
    }

    private byte[] comfyUi(String prompt) throws Exception {
        URI uri = URI.create(comfyUrl.replaceAll("/+$", "") + "/prompt");
        Map<String, Object> body = Map.of(
                "prompt", Map.of(),
                "extra_data", Map.of("prompt", prompt));
        HttpResponse<byte[]> response = http.send(
                HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(30))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                        .build(),
                HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("ComfyUI HTTP " + response.statusCode());
        }
        throw new IllegalStateException("ComfyUI requires a workflow/API graph mapping; no workflow configured");
    }

    private String firstText(JsonNode root, String... names) {
        for (String name : names) {
            if (root.has(name) && root.get(name).isTextual()) return root.get(name).asText();
        }
        return null;
    }

    private boolean nonBlank(String value) {
        return value != null && !value.isBlank();
    }
}
