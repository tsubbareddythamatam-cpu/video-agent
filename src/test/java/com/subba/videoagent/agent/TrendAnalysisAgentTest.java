package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class TrendAnalysisAgentTest {

    private final ProviderManagerService providers = mock(ProviderManagerService.class);
    private final TrendAnalysisAgent agent = new TrendAnalysisAgent(providers);

    @Test
    void nameIsStable() {
        assertThat(agent.name()).isEqualTo("TrendAnalysisAgent");
    }

    @Test
    void analyseReturnsProviderTextAndPassesTheNiche() {
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        when(providers.chat(anyString(), user.capture())).thenReturn("1. Topic A — reason");
        assertThat(agent.analyse("Shiva stories")).isEqualTo("1. Topic A — reason");
        assertThat(user.getValue()).contains("Shiva stories");
    }

    @Test
    void runStoresTrendsAsTheJobBrief() {
        when(providers.chat(anyString(), anyString())).thenReturn("trends");
        VideoJob job = new VideoJob("Niche");
        agent.run(job);
        assertThat(job.getBrief()).isEqualTo("trends");
    }

    @Test
    void providerFailurePropagates() {
        when(providers.chat(anyString(), anyString())).thenThrow(new RuntimeException("down"));
        assertThatThrownBy(() -> agent.analyse("x"))
                .isInstanceOf(RuntimeException.class).hasMessage("down");
    }
}
