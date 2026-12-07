package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class CommunityAgentTest {

    private final ProviderManagerService providers = mock(ProviderManagerService.class);
    private final CommunityAgent agent = new CommunityAgent(providers);

    @Test
    void nameIsStable() {
        assertThat(agent.name()).isEqualTo("CommunityAgent");
    }

    @Test
    void draftsAReplyForAComment() {
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        when(providers.chat(anyString(), user.capture())).thenReturn("Dhanyavadalu 🙏");
        assertThat(agent.draftReply("Super video anna!")).isEqualTo("Dhanyavadalu 🙏");
        assertThat(user.getValue()).contains("Super video anna!");
    }

    @Test
    void blankCommentIsRejected() {
        assertThatThrownBy(() -> agent.draftReply("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Comment text is required");
        verifyNoInteractions(providers);
    }

    @Test
    void nullCommentIsRejected() {
        assertThatThrownBy(() -> agent.draftReply(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void runIsANoOpProbe() {
        agent.run(new VideoJob("Topic"));
        verifyNoInteractions(providers);
    }

    @Test
    void providerFailurePropagates() {
        when(providers.chat(anyString(), anyString())).thenThrow(new RuntimeException("down"));
        assertThatThrownBy(() -> agent.draftReply("hi"))
                .isInstanceOf(RuntimeException.class).hasMessage("down");
    }
}
