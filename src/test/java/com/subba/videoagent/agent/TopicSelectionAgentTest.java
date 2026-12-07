package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class TopicSelectionAgentTest {

    private final ProviderManagerService providers = mock(ProviderManagerService.class);
    private final TopicSelectionAgent agent = new TopicSelectionAgent(providers);

    @Test
    void nameIsStable() {
        assertThat(agent.name()).isEqualTo("TopicSelectionAgent");
    }

    @Test
    void selectReturnsTheRawProviderReply() {
        when(providers.chat(anyString(), anyString())).thenReturn("TOPIC: A\nREASON: B");
        assertThat(agent.select("niche", "candidates")).isEqualTo("TOPIC: A\nREASON: B");
    }

    @Test
    void parseTopicExtractsTheTopicLine() {
        assertThat(TopicSelectionAgent.parseTopic("TOPIC: Shiva Third Eye\nREASON: x"))
                .isEqualTo("Shiva Third Eye");
    }

    @Test
    void parseTopicIsCaseInsensitiveAndTrims() {
        assertThat(TopicSelectionAgent.parseTopic("intro\n  topic:   Hanuman Leap  \nmore"))
                .isEqualTo("Hanuman Leap");
    }

    @Test
    void parseTopicReturnsNullWhenNoTopicLine() {
        assertThat(TopicSelectionAgent.parseTopic("REASON only")).isNull();
    }

    @Test
    void parseTopicHandlesNull() {
        assertThat(TopicSelectionAgent.parseTopic(null)).isNull();
    }

    @Test
    void runIsANoOpProbe() {
        VideoJob job = new VideoJob("Topic");
        agent.run(job);
        assertThat(job.getBrief()).isNull();
        verifyNoInteractions(providers);
    }

    @Test
    void providerFailurePropagates() {
        when(providers.chat(anyString(), anyString())).thenThrow(new RuntimeException("down"));
        assertThatThrownBy(() -> agent.select("n", "c"))
                .isInstanceOf(RuntimeException.class).hasMessage("down");
    }
}
