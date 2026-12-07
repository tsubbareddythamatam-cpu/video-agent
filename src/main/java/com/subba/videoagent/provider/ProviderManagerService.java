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

/**
 * PROVIDER LAYER — the failover chain every text agent talks through.
 *
 * Providers are tried in the configured order
 * (video-agent.providers.order, default gemini,openai,claude,deepseek,ollama).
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

    public ProviderManagerService(List<ProviderAdapter> adapters,
                                  CostControlAgent costControl,
                                  @Value("${video-agent.providers.order:gemini,openai,claude,deepseek,ollama}") String order) {
        this.costControl = costControl;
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
        for (ProviderAdapter adapter : chain) {
            if (!adapter.available()) continue;
            try {
                String out = adapter.chat(system, user);
                lastProviderUsed = adapter.name();
                costControl.noteProviderUse(adapter.name());
                log.info("Provider '{}' served a chat call", adapter.name());
                return out;
            } catch (RuntimeException e) {
                failures.add(adapter.name() + ": " + e.getMessage());
                log.warn("Provider '{}' failed, failing over. Cause: {}", adapter.name(), e.getMessage());
            }
        }
        throw new IllegalStateException("No AI provider could serve this call. "
                + "Configure at least one provider (GEMINI_API_KEY, OPENAI_API_KEY, "
                + "ANTHROPIC_API_KEY, DEEPSEEK_API_KEY or OLLAMA_BASE_URL). Failures: " + failures);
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
