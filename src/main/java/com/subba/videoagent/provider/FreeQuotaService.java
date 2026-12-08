package com.subba.videoagent.provider;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class FreeQuotaService {

    private static final long RESET_HOURS = 24;
    private static final String[] PROVIDERS = {
            "muse", "gemini", "openai", "claude", "deepseek",
            "huggingface", "pollinations", "ollama", "comfyui"
    };

    private final Map<String, Integer> limits = new ConcurrentHashMap<>();
    private final Map<String, Integer> used = new ConcurrentHashMap<>();
    private final Map<String, LocalDateTime> windowStarted = new ConcurrentHashMap<>();
    private final Path policyFile;
    private final Path stateFile;

    public FreeQuotaService(int muse, int gemini, int openai, int claude,
                            int deepseek, int huggingFace, int pollinations, int ollama) {
        this(muse, gemini, openai, claude, deepseek, huggingFace, pollinations, ollama, "./work");
    }

    @Autowired
    public FreeQuotaService(
            @Value("${video-agent.free-quota.muse:50}") int muse,
            @Value("${video-agent.free-quota.gemini:30}") int gemini,
            @Value("${video-agent.free-quota.openai:50}") int openai,
            @Value("${video-agent.free-quota.claude:50}") int claude,
            @Value("${video-agent.free-quota.deepseek:50}") int deepseek,
            @Value("${video-agent.free-quota.huggingface:100}") int huggingFace,
            @Value("${video-agent.free-quota.pollinations:1000}") int pollinations,
            @Value("${video-agent.free-quota.ollama:-1}") int ollama,
            @Value("${video-agent.work-dir:./work}") String workDir) {
        limits.put("muse", muse);
        limits.put("gemini", gemini);
        limits.put("openai", openai);
        limits.put("claude", claude);
        limits.put("deepseek", deepseek);
        limits.put("huggingface", huggingFace);
        limits.put("pollinations", pollinations);
        limits.put("ollama", ollama);
        limits.put("comfyui", -1);
        Path directory = Path.of(workDir);
        this.policyFile = directory.resolve("free-quota.properties");
        this.stateFile = directory.resolve("free-quota-usage.properties");
        reloadPolicy();
        loadState();
    }

    public synchronized boolean tryConsume(String provider, int units) {
        if (units < 0) throw new IllegalArgumentException("Quota units cannot be negative.");
        reloadPolicy();
        resetIfNeeded(provider);
        int limit = limits.getOrDefault(provider, -1);
        if (limit < 0) return true;
        int usedNow = used.getOrDefault(provider, 0);
        if (units > limit - usedNow) return false;
        if (units > 0) windowStarted.putIfAbsent(provider, LocalDateTime.now());
        used.put(provider, usedNow + units);
        persistState();
        return true;
    }

    public synchronized void markExhausted(String provider) {
        reloadPolicy();
        resetIfNeeded(provider);
        int limit = limits.getOrDefault(provider, -1);
        if (limit < 0) return;
        used.put(provider, limit);
        windowStarted.putIfAbsent(provider, LocalDateTime.now());
        persistState();
    }

    public synchronized int remaining(String provider) {
        reloadPolicy();
        resetIfNeeded(provider);
        int limit = limits.getOrDefault(provider, -1);
        if (limit < 0) return Integer.MAX_VALUE;
        return Math.max(0, limit - used.getOrDefault(provider, 0));
    }

    public synchronized Map<String, Integer> remainingAll() {
        reloadPolicy();
        Map<String, Integer> result = new ConcurrentHashMap<>();
        for (String provider : limits.keySet()) result.put(provider, remaining(provider));
        return result;
    }

    public synchronized LocalDateTime nextReset(Collection<String> providers) {
        reloadPolicy();
        LocalDateTime earliest = null;
        for (String provider : providers) {
            resetIfNeeded(provider);
            int limit = limits.getOrDefault(provider, -1);
            if (limit < 0) continue;
            LocalDateTime started = windowStarted.get(provider);
            if (started == null) continue;
            LocalDateTime resetAt = started.plusHours(RESET_HOURS);
            if (earliest == null || resetAt.isBefore(earliest)) earliest = resetAt;
        }
        return earliest == null && !providers.isEmpty()
                ? LocalDateTime.now().plusHours(RESET_HOURS)
                : earliest;
    }

    private void resetIfNeeded(String provider) {
        LocalDateTime started = windowStarted.get(provider);
        if (started != null && !LocalDateTime.now().isBefore(started.plusHours(RESET_HOURS))) {
            used.remove(provider);
            windowStarted.remove(provider);
            persistState();
        }
    }

    /** Reads work/free-quota.properties on every quota check. */
    public synchronized void reloadPolicy() {
        if (!Files.exists(policyFile)) return;
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(policyFile)) {
            properties.load(input);
            for (String provider : PROVIDERS) {
                String value = properties.getProperty(provider);
                if (value != null && !value.isBlank()) {
                    limits.put(provider, Integer.parseInt(value.strip()));
                }
            }
        } catch (IOException | NumberFormatException e) {
            throw new IllegalArgumentException("Invalid work/free-quota.properties: " + e.getMessage(), e);
        }
    }

    private synchronized void loadState() {
        if (!Files.exists(stateFile)) return;
        Properties state = new Properties();
        try (InputStream input = Files.newInputStream(stateFile)) {
            state.load(input);
            for (String provider : PROVIDERS) {
                String count = state.getProperty("used." + provider);
                String started = state.getProperty("started." + provider);
                if (count != null) used.put(provider, Integer.parseInt(count));
                if (started != null) windowStarted.put(provider, LocalDateTime.parse(started));
            }
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Could not load persisted free quota usage from " + stateFile, e);
        }
    }

    private synchronized void persistState() {
        Properties state = new Properties();
        for (String provider : PROVIDERS) {
            if (used.containsKey(provider)) state.setProperty("used." + provider, used.get(provider).toString());
            if (windowStarted.containsKey(provider)) {
                state.setProperty("started." + provider, windowStarted.get(provider).toString());
            }
        }
        Path temporary = stateFile.resolveSibling(stateFile.getFileName() + ".tmp");
        try {
            Files.createDirectories(stateFile.getParent());
            try (OutputStream output = Files.newOutputStream(temporary)) {
                state.store(output, "Persisted estimated free quota usage; do not edit.");
            }
            try {
                Files.move(temporary, stateFile, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temporary, stateFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not persist free quota usage to " + stateFile, e);
        }
    }
}
