package com.subba.videoagent.provider;

import com.subba.videoagent.support.ChatClientMocks;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ProviderConfig bean methods are plain factory calls: with a blank key the
 * adapter must come back unconfigured; with any key set it must build a real
 * (offline-constructed) chat model and report available.
 */
class ProviderConfigTest {

    private final ProviderConfig config = new ProviderConfig();

    @Test
    void geminiFollowsTheApiKey() {
        ChatClient.Builder builder = ChatClientMocks.returning("x").builder();

        assertThat(config.geminiAdapter(builder, "").available()).isFalse();
        assertThat(config.geminiAdapter(builder, null).available()).isFalse();

        ProviderAdapter active = config.geminiAdapter(builder, "fake-key");
        assertThat(active.available()).isTrue();
        assertThat(active.name()).isEqualTo("gemini");
    }

    @Test
    void openAiFreeKeyIsGatedOnItsKey() {
        assertThat(config.openAiAdapter("", "gpt-4o-mini").available()).isFalse();
        ProviderAdapter active = config.openAiAdapter("sk-free-fake", "gpt-4o-mini");
        assertThat(active.available()).isTrue();
    }

    @Test
    void claudeFreeKeyIsGatedOnItsKey() {
        assertThat(config.claudeAdapter(null, "claude-sonnet-4-5").available()).isFalse();
        assertThat(config.claudeAdapter("sk-ant-free-fake", "claude-sonnet-4-5").available()).isTrue();
    }

    @Test
    void deepSeekFreeKeyIsGatedOnItsKey() {
        assertThat(config.deepSeekAdapter("", "https://api.deepseek.com", "deepseek-chat")
                .available()).isFalse();
        assertThat(config.deepSeekAdapter("sk-free-fake", "https://api.deepseek.com", "deepseek-chat")
                .available()).isTrue();
    }

    @Test
    void ollamaIsGatedOnItsBaseUrl() {
        assertThat(config.ollamaAdapter("", "llama3.1").available()).isFalse();
        assertThat(config.ollamaAdapter(null, "llama3.1").available()).isFalse();
        ProviderAdapter active = config.ollamaAdapter("http://localhost:11434", "llama3.1");
        assertThat(active.available()).isTrue();
        assertThat(active.name()).isEqualTo("ollama");
    }
}
