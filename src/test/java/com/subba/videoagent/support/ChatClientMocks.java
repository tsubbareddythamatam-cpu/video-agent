package com.subba.videoagent.support;

import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.content.Media;

import java.util.function.Consumer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Builds a fully stubbed ChatClient (+ its Builder) for agent unit tests.
 *
 * The fluent chain is stubbed end to end:
 *   builder.build() -> client
 *   client.prompt() -> spec
 *   spec.system(String) / spec.user(String) / spec.user(Consumer) -> spec
 *   spec.call() -> callSpec
 *   callSpec.content() -> the configured content (or throws)
 *
 * The UserSpec handed to a user(Consumer) is itself a mock whose
 * text()/media() return it, so QcAgent's media-carrying prompt works.
 */
public final class ChatClientMocks {

    /** A stubbed ChatClient, its Builder, and captors for prompt parts. */
    public record MockedChat(ChatClient.Builder builder,
                             ChatClient client,
                             ChatClient.ChatClientRequestSpec spec,
                             ArgumentCaptor<String> systemCaptor,
                             ArgumentCaptor<String> userCaptor) {}

    private ChatClientMocks() {}

    /** ChatClient whose call().content() returns {@code content}. */
    public static MockedChat returning(String content) {
        ChatClient.CallResponseSpec call = mock(ChatClient.CallResponseSpec.class);
        when(call.content()).thenReturn(content);
        return wire(call);
    }

    /** ChatClient whose call() throws {@code failure}. */
    public static MockedChat failing(RuntimeException failure) {
        ChatClient.ChatClientRequestSpec spec = mock(ChatClient.ChatClientRequestSpec.class);
        when(spec.call()).thenThrow(failure);
        return wireSpec(spec);
    }

    private static MockedChat wire(ChatClient.CallResponseSpec call) {
        ChatClient.ChatClientRequestSpec spec = mock(ChatClient.ChatClientRequestSpec.class);
        when(spec.call()).thenReturn(call);
        return wireSpec(spec);
    }

    private static MockedChat wireSpec(ChatClient.ChatClientRequestSpec spec) {
        ArgumentCaptor<String> systemCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> userCaptor = ArgumentCaptor.forClass(String.class);

        ChatClient client = mock(ChatClient.class);
        when(client.prompt()).thenReturn(spec);
        when(spec.system(systemCaptor.capture())).thenReturn(spec);
        when(spec.user(userCaptor.capture())).thenReturn(spec);
        when(spec.user(anyConsumer())).thenAnswer(invocation -> {
            Consumer<ChatClient.PromptUserSpec> consumer = invocation.getArgument(0);
            ChatClient.PromptUserSpec userSpec = mock(ChatClient.PromptUserSpec.class);
            when(userSpec.text(anyString())).thenReturn(userSpec);
            when(userSpec.media(any(Media[].class))).thenReturn(userSpec);
            consumer.accept(userSpec);
            return spec;
        });

        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(client);
        return new MockedChat(builder, client, spec, systemCaptor, userCaptor);
    }

    @SuppressWarnings("unchecked")
    private static Consumer<ChatClient.PromptUserSpec> anyConsumer() {
        return any(Consumer.class);
    }
}
