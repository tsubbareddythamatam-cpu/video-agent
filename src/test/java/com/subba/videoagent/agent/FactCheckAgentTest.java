package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class FactCheckAgentTest {

    private final ProviderManagerService providers = mock(ProviderManagerService.class);
    private final FactCheckAgent agent = new FactCheckAgent(providers);

    @Test
    void nameIsStable() {
        assertThat(agent.name()).isEqualTo("FactCheckAgent");
    }

    @Test
    void checkReturnsCleanedBrief() {
        when(providers.chat(anyString(), anyString())).thenReturn("clean brief");
        assertThat(agent.check("Topic", "raw")).isEqualTo("clean brief");
    }

    @Test
    void runReplacesAnExistingBriefWithTheCheckedOne() {
        when(providers.chat(anyString(), anyString())).thenReturn("checked");
        VideoJob job = new VideoJob("Topic");
        job.setBrief("raw");
        agent.run(job);
        assertThat(job.getBrief()).isEqualTo("checked");
    }

    @Test
    void runSkipsJobsWithoutABrief() {
        VideoJob job = new VideoJob("Topic");
        agent.run(job);
        assertThat(job.getBrief()).isNull();
        verifyNoInteractions(providers);
    }

    @Test
    void runSkipsBlankBriefs() {
        VideoJob job = new VideoJob("Topic");
        job.setBrief("   ");
        agent.run(job);
        assertThat(job.getBrief()).isEqualTo("   ");
        verifyNoInteractions(providers);
    }

    @Test
    void providerFailurePropagates() {
        when(providers.chat(anyString(), anyString())).thenThrow(new RuntimeException("down"));
        assertThatThrownBy(() -> agent.check("t", "b"))
                .isInstanceOf(RuntimeException.class).hasMessage("down");
    }
}
