package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.support.ChatClientMocks;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CopyrightCheckAgentTest {

    private CopyrightCheckAgent agentReturning(String verdict) {
        return new CopyrightCheckAgent(ChatClientMocks.returning(verdict).builder());
    }

    private static VideoJob job() {
        VideoJob job = new VideoJob("Shiva");
        job.setScript("original script");
        job.setStatus(VideoJob.Status.QC_PASSED);
        return job;
    }

    @Test
    void nameIsStable() {
        assertThat(agentReturning("LOW").name()).isEqualTo("CopyrightCheckAgent");
    }

    @Test
    void lowRiskPasses() {
        VideoJob job = job();
        agentReturning("LOW\nOriginal script, generated music.").run(job);
        assertThat(job.getCopyrightRisk()).isEqualTo("LOW");
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.COPYRIGHT_PASSED);
        assertThat(job.getCopyrightReport()).startsWith("LOW");
    }

    @Test
    void highRiskBlocksThePipeline() {
        VideoJob job = job();
        agentReturning("HIGH\nFilm song audio.").run(job);
        assertThat(job.getCopyrightRisk()).isEqualTo("HIGH");
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.COPYRIGHT_BLOCKED);
    }

    @Test
    void mediumRiskPassesButIsRecorded() {
        VideoJob job = job();
        agentReturning("MEDIUM\nTraditional chant, uncertain recording.").run(job);
        assertThat(job.getCopyrightRisk()).isEqualTo("MEDIUM");
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.COPYRIGHT_PASSED);
    }

    @Test
    void unparseableVerdictDefaultsToMedium() {
        VideoJob job = job();
        agentReturning("I cannot decide\nreasons").run(job);
        assertThat(job.getCopyrightRisk()).isEqualTo("MEDIUM");
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.COPYRIGHT_PASSED);
    }

    @Test
    void nullVerdictDefaultsToMedium() {
        VideoJob job = job();
        agentReturning(null).run(job);
        assertThat(job.getCopyrightRisk()).isEqualTo("MEDIUM");
        assertThat(job.getCopyrightReport()).isNull();
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.COPYRIGHT_PASSED);
    }

    @Test
    void scriptAndPlannedAudioAreSentToTheModel() {
        ChatClientMocks.MockedChat chat = ChatClientMocks.returning("LOW");
        VideoJob job = job();
        job.setPlannedAudio("movie song from YouTube");
        new CopyrightCheckAgent(chat.builder()).run(job);
        assertThat(chat.userCaptor().getValue())
                .contains("original script")
                .contains("movie song from YouTube");
    }

    @Test
    void providerFailurePropagates() {
        CopyrightCheckAgent agent = new CopyrightCheckAgent(
                ChatClientMocks.failing(new RuntimeException("down")).builder());
        assertThatThrownBy(() -> agent.run(job()))
                .isInstanceOf(RuntimeException.class).hasMessage("down");
    }
}
