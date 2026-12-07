package com.subba.videoagent.provider;

import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.anthropic.api.AnthropicApi;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * PROVIDER LAYER — builds one ProviderAdapter per provider, each gated on
 * its own config under video-agent.providers.* in application.yml:
 *
 *   gemini    Spring AI Google GenAI (the app's default ChatClient);
 *             active when GEMINI_API_KEY is set.
 *   openai    active when OPENAI_API_KEY is set.
 *   claude    active when ANTHROPIC_API_KEY is set.
 *   deepseek  OpenAI-compatible API; active when DEEPSEEK_API_KEY is set.
 *   ollama    local models; active when OLLAMA_BASE_URL is set
 *             (e.g. http://localhost:11434).
 *
 * An inactive adapter holds no ChatClient and reports available() == false,
 * so the app starts fine with only Gemini configured (the Phase 1 setup).
 * The non-Gemini chat models are built by hand here (model libraries only,
 * no extra starters) so their auto-configuration can never fight over the
 * default ChatClient that QcAgent uses for vision.
 */
@Configuration
public class ProviderConfig {

    @Bean("gemini")
    public ProviderAdapter geminiAdapter(ChatClient.Builder builder,
                                         @Value("${spring.ai.google.genai.api-key:}") String apiKey) {
        boolean configured = apiKey != null && !apiKey.isBlank();
        return new ChatClientProviderAdapter("gemini",
                configured ? builder.build() : null, "gemini-2.5-flash");
    }

    @Bean("openai")
    public ProviderAdapter openAiAdapter(
            @Value("${video-agent.providers.openai.api-key:}") String apiKey,
            @Value("${video-agent.providers.openai.model:gpt-4o-mini}") String model) {
        if (apiKey == null || apiKey.isBlank()) {
            return new ChatClientProviderAdapter("openai", null, model);
        }
        OpenAiApi api = OpenAiApi.builder().apiKey(apiKey).build();
        OpenAiChatModel chatModel = OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder().model(model).temperature(0.7).build())
                .build();
        return new ChatClientProviderAdapter("openai", ChatClient.create(chatModel), model);
    }

    @Bean("claude")
    public ProviderAdapter claudeAdapter(
            @Value("${video-agent.providers.claude.api-key:}") String apiKey,
            @Value("${video-agent.providers.claude.model:claude-sonnet-4-5}") String model) {
        if (apiKey == null || apiKey.isBlank()) {
            return new ChatClientProviderAdapter("claude", null, model);
        }
        AnthropicApi api = AnthropicApi.builder().apiKey(apiKey).build();
        AnthropicChatModel chatModel = AnthropicChatModel.builder()
                .anthropicApi(api)
                .defaultOptions(AnthropicChatOptions.builder()
                        .model(model).maxTokens(2048).temperature(0.7).build())
                .build();
        return new ChatClientProviderAdapter("claude", ChatClient.create(chatModel), model);
    }

    @Bean("deepseek")
    public ProviderAdapter deepSeekAdapter(
            @Value("${video-agent.providers.deepseek.api-key:}") String apiKey,
            @Value("${video-agent.providers.deepseek.base-url:https://api.deepseek.com}") String baseUrl,
            @Value("${video-agent.providers.deepseek.model:deepseek-chat}") String model) {
        if (apiKey == null || apiKey.isBlank()) {
            return new ChatClientProviderAdapter("deepseek", null, model);
        }
        // DeepSeek speaks the OpenAI protocol but serves /chat/completions
        // directly under the base URL (no /v1 prefix).
        OpenAiApi api = OpenAiApi.builder()
                .baseUrl(baseUrl)
                .completionsPath("/chat/completions")
                .apiKey(apiKey)
                .build();
        OpenAiChatModel chatModel = OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder().model(model).temperature(0.7).build())
                .build();
        return new ChatClientProviderAdapter("deepseek", ChatClient.create(chatModel), model);
    }

    @Bean("ollama")
    public ProviderAdapter ollamaAdapter(
            @Value("${video-agent.providers.ollama.base-url:}") String baseUrl,
            @Value("${video-agent.providers.ollama.model:llama3.1}") String model) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return new ChatClientProviderAdapter("ollama", null, model);
        }
        OllamaApi api = OllamaApi.builder().baseUrl(baseUrl).build();
        OllamaChatModel chatModel = OllamaChatModel.builder()
                .ollamaApi(api)
                .defaultOptions(OllamaChatOptions.builder().model(model).temperature(0.7).build())
                .build();
        return new ChatClientProviderAdapter("ollama", ChatClient.create(chatModel), model);
    }
}
