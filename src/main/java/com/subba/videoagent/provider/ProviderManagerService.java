package com.subba.videoagent.provider;

import com.subba.videoagent.agent.CostControlAgent;
import com.subba.videoagent.model.VideoJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * PROVIDER LAYER — the failover chain every text agent talks through.
 *
 * Providers are tried in the configured order
 * (video-agent.providers.order, default gemini,ollama,openai,claude,deepseek).
 * Unconfigured providers are skipped; on any exception the next provider is
 * tried. The provider that finally serves the call is recorded with
 * CostControlAgent (provider-usage.csv + in-memory counts) and remembered
 * in lastProviderUsed.
 *
 * If NO provider is configured, chat() fails fast with a message naming the
 * env vars to set — same spirit as the Phase 1 budget guard.
 */
@Service
public class ProviderManagerService {

    private static final Logger log = LoggerFactory.getLogger(ProviderManagerService.class);

    private final List<ProviderAdapter> chain;   // configured order, available or not
    private final CostControlAgent costControl;
    private volatile String lastProviderUsed;
    private final FreeQuotaService quota;

    public ProviderManagerService(List<ProviderAdapter> adapters,
                                  CostControlAgent costControl,
                                  String order) {
        this(adapters, costControl, order, null);
    }

    @Autowired
    public ProviderManagerService(List<ProviderAdapter> adapters,
                                  CostControlAgent costControl,
                                  @Value("${video-agent.providers.order:gemini,ollama,openai,claude,deepseek}") String order,
                                  FreeQuotaService quota) {
        this.costControl = costControl;
        this.quota = quota;
        Map<String, ProviderAdapter> byName = new LinkedHashMap<>();
        for (ProviderAdapter a : adapters) byName.put(a.name(), a);
        List<ProviderAdapter> ordered = new ArrayList<>();
        Arrays.stream(order.split(","))
                .map(String::strip)
                .filter(byName::containsKey)
                .forEach(name -> ordered.add(byName.get(name)));
        // Any adapter not named in the order list goes last, in bean order.
        for (ProviderAdapter a : adapters) {
            if (!ordered.contains(a)) ordered.add(a);
        }
        this.chain = List.copyOf(ordered);
        log.info("Provider chain: {}", chain.stream()
                .map(a -> a.name() + (a.available() ? "" : " (not configured)"))
                .toList());
    }

    /** Chat with failover. system may be null. */
    public String chat(String system, String user) {
        List<String> failures = new ArrayList<>();
        List<String> quotaBlockedProviders = new ArrayList<>();
        int configuredProviders = 0;
        for (ProviderAdapter adapter : chain) {
            if (!adapter.available()) continue;
            configuredProviders++;
            int estimatedUnits = Math.max(1,
                    (user == null ? 0 : user.length()) / 4
                            + (system == null ? 0 : system.length()) / 8);
            if (quota != null && !quota.tryConsume(adapter.name(), estimatedUnits)) {
                log.warn("Free quota exhausted for provider '{}'; trying next provider", adapter.name());
                quotaBlockedProviders.add(adapter.name());
                continue;
            }
            try {
                String out = adapter.chat(system, user);
                if (quota != null && out != null && !out.isBlank()) {
                    int estimatedOutputUnits = Math.max(1, out.length() / 4);
                    if (!quota.tryConsume(adapter.name(), estimatedOutputUnits)) {
                        quota.markExhausted(adapter.name());
                    }
                }
                lastProviderUsed = adapter.name();
                costControl.noteProviderUse(adapter.name());
                log.info("Provider '{}' served a chat call", adapter.name());
                return out;
            } catch (RuntimeException e) {
                failures.add(adapter.name() + ": " + e.getMessage());
                if (quota != null && isQuotaLimitError(e)) {
                    quota.markExhausted(adapter.name());
                    quotaBlockedProviders.add(adapter.name());
                }
                log.warn("Provider '{}' failed, failing over. Cause: {}", adapter.name(), e.getMessage());
            }
        }
        if (configuredProviders > 0 && quotaBlockedProviders.size() == configuredProviders) {
            throw new FreeQuotaExhaustedException(
                    "All configured free AI providers are exhausted. The job is checkpointed and will resume "
                            + "when quota refreshes. Providers: " + quotaBlockedProviders,
                    quota == null ? null : quota.nextReset(quotaBlockedProviders));
        }
        throw new IllegalStateException("No AI provider could serve this call. "
                + "Configure an explicitly free-tier key (GEMINI_FREE_API_KEY, OPENAI_FREE_API_KEY, "
                + "ANTHROPIC_FREE_API_KEY, DEEPSEEK_FREE_API_KEY) or local OLLAMA_BASE_URL. "
                + "Paid-key environment variables are not read. Failures: " + failures);
    }

    private boolean isQuotaLimitError(RuntimeException error) {
        String message = error.getMessage() == null ? "" : error.getMessage().toLowerCase();
        return message.contains("quota") || message.contains("rate limit")
                || message.contains("resource_exhausted") || message.contains("insufficient_quota")
                || message.contains("ratelimit") || message.contains("429");
    }

    /** Chat for a specific job (same failover; kept for call-site clarity). */
    public String chat(VideoJob job, String system, String user) {
        return chat(system, user);
    }

    /** Names of the providers that are configured right now, in chain order. */
    public List<String> activeProviders() {
        return chain.stream().filter(ProviderAdapter::available).map(ProviderAdapter::name).toList();
    }

    /** All providers in chain order with their availability. */
    public Map<String, Boolean> providerAvailability() {
        Map<String, Boolean> out = new LinkedHashMap<>();
        for (ProviderAdapter a : chain) out.put(a.name(), a.available());
        return out;
    }

    public String lastProviderUsed() { return lastProviderUsed; }
}
