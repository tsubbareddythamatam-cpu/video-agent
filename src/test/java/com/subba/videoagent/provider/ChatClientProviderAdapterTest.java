package com.subba.videoagent.provider;

import com.subba.videoagent.support.ChatClientMocks;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ChatClientProviderAdapterTest {

    @Test
    void unconfiguredAdapterIsUnavailableAndChatThrows() {
        ChatClientProviderAdapter adapter = new ChatClientProviderAdapter("openai", null, "gpt-4o-mini");

        assertThat(adapter.available()).isFalse();
        assertThat(adapter.name()).isEqualTo("openai");
        assertThat(adapter.model()).isEqualTo("gpt-4o-mini");
        assertThatThrownBy(() -> adapter.chat("s", "u"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("is not configured");
    }

    @Test
    void chatReturnsContentAndSetsSystemPrompt() {
        ChatClientMocks.MockedChat chat = ChatClientMocks.returning("the answer");
        ChatClientProviderAdapter adapter =
                new ChatClientProviderAdapter("gemini", chat.client(), "gemini-2.5-flash");

        assertThat(adapter.available()).isTrue();
        assertThat(adapter.chat("be nice", "question")).isEqualTo("the answer");
        assertThat(chat.systemCaptor().getValue()).isEqualTo("be nice");
        assertThat(chat.userCaptor().getValue()).isEqualTo("question");
    }

    @Test
    void blankSystemPromptIsNotApplied() {
        ChatClientMocks.MockedChat chat = ChatClientMocks.returning("ok");
        ChatClientProviderAdapter adapter =
                new ChatClientProviderAdapter("gemini", chat.client(), "m");

        assertThat(adapter.chat("  ", "u")).isEqualTo("ok");
        assertThat(adapter.chat((String) null, "u")).isEqualTo("ok");
        verify(chat.spec(), never()).system(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void singleArgumentChatPassesNullSystem() {
        ChatClientMocks.MockedChat chat = ChatClientMocks.returning("ok");
        ChatClientProviderAdapter adapter =
                new ChatClientProviderAdapter("gemini", chat.client(), "m");

        assertThat(adapter.chat("just user")).isEqualTo("ok");
    }

    @Test
    void emptyProviderResponseIsAnError() {
        ChatClientProviderAdapter blank = new ChatClientProviderAdapter(
                "gemini", ChatClientMocks.returning("   ").client(), "m");
        assertThatThrownBy(() -> blank.chat("s", "u"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empty response");

        ChatClientProviderAdapter nullContent = new ChatClientProviderAdapter(
                "gemini", ChatClientMocks.returning(null).client(), "m");
        assertThatThrownBy(() -> nullContent.chat("s", "u"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empty response");
    }

    @Test
    void providerExceptionPropagates() {
        ChatClientProviderAdapter adapter = new ChatClientProviderAdapter(
                "gemini", ChatClientMocks.failing(new RuntimeException("429")).client(), "m");
        assertThatThrownBy(() -> adapter.chat("s", "u"))
                .isInstanceOf(RuntimeException.class).hasMessage("429");
    }
}
