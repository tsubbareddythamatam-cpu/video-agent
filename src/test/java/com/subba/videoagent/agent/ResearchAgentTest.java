package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ResearchAgentTest {

    private final ProviderManagerService providers = mock(ProviderManagerService.class);
    private final ResearchAgent agent = new ResearchAgent(providers);

    @Test
    void nameIsStable() {
        assertThat(agent.name()).isEqualTo("ResearchAgent");
    }

    @Test
    void researchReturnsBriefAndPassesTopic() {
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        when(providers.chat(anyString(), user.capture())).thenReturn("STORY: ...");
        assertThat(agent.research("Neelakanth")).isEqualTo("STORY: ...");
        assertThat(user.getValue()).contains("Neelakanth");
    }

    @Test
    void runStoresBriefOnTheJob() {
        when(providers.chat(anyString(), anyString())).thenReturn("brief");
        VideoJob job = new VideoJob("Topic");
        agent.run(job);
        assertThat(job.getBrief()).isEqualTo("brief");
    }

    @Test
    void providerFailurePropagates() {
        when(providers.chat(anyString(), anyString())).thenThrow(new RuntimeException("down"));
        assertThatThrownBy(() -> agent.research("x"))
                .isInstanceOf(RuntimeException.class).hasMessage("down");
    }
}
