package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ScriptAgentTest {

    private final ProviderManagerService providers = mock(ProviderManagerService.class);
    private final ScriptAgent agent = new ScriptAgent(providers);

    @Test
    void nameAndDefaultHealth() {
        assertThat(agent.name()).isEqualTo("ScriptAgent");
        assertThat(agent.health()).isEqualTo("UP");
    }

    @Test
    void writesScriptAndAdvancesStatus() {
        when(providers.chat(anyString(), anyString())).thenReturn("[0-3s] script");
        VideoJob job = new VideoJob("Shiva opens his eyes");

        agent.run(job);

        assertThat(job.getScript()).isEqualTo("[0-3s] script");
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.SCRIPTED);
    }

    @Test
    void userPromptContainsTopicAndTeluguRulesInSystem() {
        ArgumentCaptor<String> system = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        when(providers.chat(system.capture(), user.capture())).thenReturn("s");

        agent.run(new VideoJob("Hanuman leaps"));

        assertThat(system.getValue()).contains("Telugu script");
        assertThat(user.getValue()).contains("Hanuman leaps");
        assertThat(user.getValue()).doesNotContain("research brief");
    }

    @Test
    void briefIsAddedAsContextWhenPresent() {
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        when(providers.chat(anyString(), user.capture())).thenReturn("s");
        VideoJob job = new VideoJob("Topic");
        job.setBrief("checked facts");

        agent.run(job);

        assertThat(user.getValue()).contains("fact-checked research brief").contains("checked facts");
    }

    @Test
    void blankBriefIsIgnored() {
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        when(providers.chat(anyString(), user.capture())).thenReturn("s");
        VideoJob job = new VideoJob("Topic");
        job.setBrief("   ");

        agent.run(job);

        assertThat(user.getValue()).doesNotContain("research brief");
    }

    @Test
    void rejectionReasonIsFedBackToTheModel() {
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        when(providers.chat(anyString(), user.capture())).thenReturn("s");
        VideoJob job = new VideoJob("Topic");
        job.setRejectionReason("dialogue too weak");

        agent.run(job);

        assertThat(user.getValue()).contains("rejected by the channel owner").contains("dialogue too weak");
    }

    @Test
    void providerFailurePropagatesAndStatusStaysNew() {
        when(providers.chat(anyString(), anyString()))
                .thenThrow(new IllegalStateException("No AI provider could serve this call"));
        VideoJob job = new VideoJob("Topic");

        assertThatThrownBy(() -> agent.run(job))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No AI provider");
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.NEW);
        assertThat(job.getScript()).isNull();
    }
}
