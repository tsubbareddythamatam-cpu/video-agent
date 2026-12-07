package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class LocalizationAgentTest {

    private final ProviderManagerService providers = mock(ProviderManagerService.class);
    private final LocalizationAgent agent = new LocalizationAgent(providers);

    private static VideoJob jobWithMetadata() {
        VideoJob job = new VideoJob("Shiva");
        job.setTitle("Shiva Title #shorts");
        job.setDescription("Description");
        job.setTags("shiva, mahadev");
        return job;
    }

    @Test
    void nameAndLanguages() {
        assertThat(agent.name()).isEqualTo("LocalizationAgent");
        assertThat(LocalizationAgent.LANGUAGES).containsExactly("Hindi", "English");
    }

    @Test
    void localizesIntoHindiAndEnglish() {
        when(providers.chat(anyString(), anyString())).thenReturn(
                "TITLE: Translated Title\nDESCRIPTION: Translated Desc\nTAGS: tag1, tag2");
        VideoJob job = jobWithMetadata();

        agent.localize(job);

        assertThat(job.getLocalizedTitles())
                .containsEntry("Hindi", "Translated Title")
                .containsEntry("English", "Translated Title");
        assertThat(job.getLocalizedDescriptions())
                .containsEntry("Hindi", "Translated Desc")
                .containsEntry("English", "Translated Desc");
        assertThat(job.getLocalizedTags())
                .containsEntry("Hindi", "tag1, tag2")
                .containsEntry("English", "tag1, tag2");
        verify(providers, times(2)).chat(anyString(), anyString());
    }

    @Test
    void partialReplyStoresOnlyTheLinesPresent() {
        when(providers.chat(anyString(), anyString())).thenReturn("TITLE: Only Title");
        VideoJob job = jobWithMetadata();

        agent.localize(job);

        assertThat(job.getLocalizedTitles()).containsEntry("Hindi", "Only Title");
        assertThat(job.getLocalizedDescriptions()).isEmpty();
        assertThat(job.getLocalizedTags()).isEmpty();
    }

    @Test
    void missingMetadataIsRejected() {
        VideoJob job = new VideoJob("Shiva");
        assertThatThrownBy(() -> agent.localize(job))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no metadata yet");
        verifyNoInteractions(providers);
    }

    @Test
    void blankTitleIsRejected() {
        VideoJob job = jobWithMetadata();
        job.setTitle("  ");
        assertThatThrownBy(() -> agent.localize(job))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void runDelegatesToLocalize() {
        when(providers.chat(anyString(), anyString()))
                .thenReturn("TITLE: T\nDESCRIPTION: D\nTAGS: x");
        VideoJob job = jobWithMetadata();
        agent.run(job);
        assertThat(job.getLocalizedTitles()).hasSize(2);
    }

    @Test
    void providerFailurePropagates() {
        when(providers.chat(anyString(), anyString())).thenThrow(new RuntimeException("down"));
        assertThatThrownBy(() -> agent.localize(jobWithMetadata()))
                .isInstanceOf(RuntimeException.class).hasMessage("down");
    }
}
