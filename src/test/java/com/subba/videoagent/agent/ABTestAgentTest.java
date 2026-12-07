package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ABTestAgentTest {

    private final ProviderManagerService providers = mock(ProviderManagerService.class);
    private final ABTestAgent agent = new ABTestAgent(providers);

    private static VideoJob jobWithTitle() {
        VideoJob job = new VideoJob("Shiva");
        job.setTitle("Original Title #shorts");
        job.setScript("script");
        return job;
    }

    @Test
    void nameIsStable() {
        assertThat(agent.name()).isEqualTo("ABTestAgent");
    }

    @Test
    void generatesThreeTitleAndThreeThumbnailVariants() {
        when(providers.chat(anyString(), anyString()))
                .thenReturn("Title One\nTitle Two\nTitle Three")
                .thenReturn("Thumb One\nThumb Two\nThumb Three");
        VideoJob job = jobWithTitle();

        agent.generateVariants(job);

        assertThat(job.getTitleVariants()).containsExactly("Title One", "Title Two", "Title Three");
        assertThat(job.getThumbnailTextVariants())
                .containsExactly("Thumb One", "Thumb Two", "Thumb Three");
    }

    @Test
    void numberingAndBlankLinesAreCleanedAndExtrasDropped() {
        when(providers.chat(anyString(), anyString()))
                .thenReturn("1. First\n\n2) Second\nThird\nFourth")
                .thenReturn("Only One");
        VideoJob job = jobWithTitle();

        agent.generateVariants(job);

        assertThat(job.getTitleVariants()).containsExactly("First", "Second", "Third");
        assertThat(job.getThumbnailTextVariants()).containsExactly("Only One");
    }

    @Test
    void nullProviderReplyYieldsEmptyVariants() {
        when(providers.chat(anyString(), anyString())).thenReturn(null);
        VideoJob job = jobWithTitle();

        agent.generateVariants(job);

        assertThat(job.getTitleVariants()).isEmpty();
        assertThat(job.getThumbnailTextVariants()).isEmpty();
    }

    @Test
    void blankTitleSkipsGenerationEntirely() {
        VideoJob job = new VideoJob("Shiva");

        agent.generateVariants(job);

        assertThat(job.getTitleVariants()).isEmpty();
        verifyNoInteractions(providers);
    }

    @Test
    void runDelegatesToGenerateVariants() {
        when(providers.chat(anyString(), anyString()))
                .thenReturn("A\nB\nC")
                .thenReturn("X\nY\nZ");
        VideoJob job = jobWithTitle();

        agent.run(job);

        assertThat(job.getTitleVariants()).hasSize(3);
        assertThat(job.getThumbnailTextVariants()).hasSize(3);
    }

    @Test
    void providerFailurePropagates() {
        when(providers.chat(anyString(), anyString())).thenThrow(new RuntimeException("down"));
        assertThatThrownBy(() -> agent.generateVariants(jobWithTitle()))
                .isInstanceOf(RuntimeException.class).hasMessage("down");
    }
}
