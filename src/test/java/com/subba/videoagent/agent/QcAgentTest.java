package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.support.ChatClientMocks;
import com.subba.videoagent.support.TestMedia;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QcAgentTest {

    @TempDir
    Path dir;

    private QcAgent agentReturning(String verdict) {
        return new QcAgent(ChatClientMocks.returning(verdict).builder(), "nose ring, fire");
    }

    private VideoJob jobWithClip() throws Exception {
        Path clip = TestMedia.createClip(dir.resolve("clip.mp4"));
        VideoJob job = new VideoJob("Shiva");
        job.setVideoFile(clip);
        job.setStatus(VideoJob.Status.VIDEO_READY);
        return job;
    }

    @Test
    void nameIsStable() {
        assertThat(agentReturning("PASS").name()).isEqualTo("QcAgent");
    }

    @Test
    void passVerdictMarksQcPassed() throws Exception {
        VideoJob job = jobWithClip();

        agentReturning("PASS\nSharp, no nose ring.").run(job);

        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.QC_PASSED);
        assertThat(job.getQcReport()).startsWith("PASS");
    }

    @Test
    void failVerdictMarksQcFailed() throws Exception {
        VideoJob job = jobWithClip();

        agentReturning("FAIL\nNose ring visible.").run(job);

        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.QC_FAILED);
    }

    @Test
    void nullVerdictCountsAsFail() throws Exception {
        VideoJob job = jobWithClip();

        agentReturning(null).run(job);

        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.QC_FAILED);
        assertThat(job.getQcReport()).isNull();
    }

    @Test
    void lowercasePassStillPasses() throws Exception {
        VideoJob job = jobWithClip();

        agentReturning("pass — looks fine").run(job);

        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.QC_PASSED);
    }

    @Test
    void unreadableVideoThrowsIOException() throws Exception {
        Path bogus = dir.resolve("not-a-video.mp4");
        Files.writeString(bogus, "this is not an mp4");
        VideoJob job = new VideoJob("Shiva");
        job.setVideoFile(bogus);

        assertThatThrownBy(() -> agentReturning("PASS").run(job))
                .isInstanceOf(IOException.class);
    }

    @Test
    void forbiddenListIsEmbeddedInTheSystemPrompt() throws Exception {
        ChatClientMocks.MockedChat chat = ChatClientMocks.returning("PASS");
        QcAgent agent = new QcAgent(chat.builder(), "CUSTOM-FORBIDDEN-ITEM");
        agent.run(jobWithClip());

        assertThat(chat.systemCaptor().getValue()).contains("CUSTOM-FORBIDDEN-ITEM");
    }

    @Test
    void providerFailurePropagates() throws Exception {
        VideoJob job = jobWithClip();
        QcAgent agent = new QcAgent(
                ChatClientMocks.failing(new RuntimeException("vision down")).builder(), "x");

        assertThatThrownBy(() -> agent.run(job))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("vision down");
    }
}
