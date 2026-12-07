package com.subba.videoagent.provider;

import org.springframework.ai.chat.client.ChatClient;

/**
 * A ProviderAdapter backed by a Spring AI ChatClient built for one
 * provider (see ProviderConfig). When the provider is not configured the
 * ChatClient is null and available() is false.
 */
public class ChatClientProviderAdapter implements ProviderAdapter {

    private final String name;
    private final ChatClient chat;   // null when not configured
    private final String model;      // for logging; may be null

    public ChatClientProviderAdapter(String name, ChatClient chat, String model) {
        this.name = name;
        this.chat = chat;
        this.model = model;
    }

    @Override
    public String name() { return name; }

    @Override
    public boolean available() { return chat != null; }

    public String model() { return model; }

    @Override
    public String chat(String system, String user) {
        if (chat == null) {
            throw new IllegalStateException("Provider '" + name + "' is not configured "
                    + "(set its API key / base URL under video-agent.providers." + name + " in application.yml)");
        }
        ChatClient.ChatClientRequestSpec spec = chat.prompt();
        if (system != null && !system.isBlank()) {
            spec = spec.system(system);
        }
        String content = spec.user(user).call().content();
        if (content == null || content.isBlank()) {
            throw new IllegalStateException("Provider '" + name + "' returned an empty response");
        }
        return content;
    }
}
