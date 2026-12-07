package com.subba.videoagent.provider;

/**
 * PROVIDER LAYER — one chat provider (Gemini, OpenAI, Claude, DeepSeek,
 * Ollama). Adapters are config-gated: an adapter whose API key / base URL
 * is not set in application.yml reports available() == false and is skipped
 * by ProviderManagerService's failover chain.
 */
public interface ProviderAdapter {

    /** Stable provider name, e.g. "gemini". */
    String name();

    /** True when this provider is configured and usable. */
    boolean available();

    /**
     * One chat completion. system may be null. Throws RuntimeException on
     * any provider error — the manager treats that as "try the next one".
     */
    String chat(String system, String user);

    /** Convenience for a single user prompt. */
    default String chat(String user) {
        return chat(null, user);
    }
}
