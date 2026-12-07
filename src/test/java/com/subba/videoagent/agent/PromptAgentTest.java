package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.support.ChatClientMocks;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PromptAgentTest {

    private static VideoJob scriptedJob() {
        VideoJob job = new VideoJob("Shiva");
        job.setScript("a script");
        job.setStatus(VideoJob.Status.SCRIPTED);
        return job;
    }

    @Test
    void nameIsStable() {
        assertThat(new PromptAgent(ChatClientMocks.returning("x").builder()).name())
                .isEqualTo("PromptAgent");
    }

    @Test
    void shortPromptPassesThrough() {
        PromptAgent agent = new PromptAgent(ChatClientMocks.returning("short prompt").builder());
        VideoJob job = scriptedJob();

        agent.run(job);

        assertThat(job.getVideoPrompt()).isEqualTo("short prompt");
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.PROMPTED);
    }

    @Test
    void oversizedPromptIsHardTrimmedTo900() {
        String big = "x".repeat(950);
        PromptAgent agent = new PromptAgent(ChatClientMocks.returning(big).builder());
        VideoJob job = scriptedJob();

        agent.run(job);

        assertThat(job.getVideoPrompt()).hasSize(900);
    }

    @Test
    void nullContentLeavesPromptNullButAdvancesStatus() {
        PromptAgent agent = new PromptAgent(ChatClientMocks.returning(null).builder());
        VideoJob job = scriptedJob();

        agent.run(job);

        assertThat(job.getVideoPrompt()).isNull();
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.PROMPTED);
    }

    @Test
    void scriptIsSentAsUserMessage() {
        ChatClientMocks.MockedChat chat = ChatClientMocks.returning("p");
        new PromptAgent(chat.builder()).run(scriptedJob());
        assertThat(chat.userCaptor().getValue()).contains("a script");
        assertThat(chat.systemCaptor().getValue()).contains("890 and 900 characters");
    }

    @Test
    void providerFailurePropagates() {
        PromptAgent agent = new PromptAgent(
                ChatClientMocks.failing(new RuntimeException("model down")).builder());
        assertThatThrownBy(() -> agent.run(scriptedJob()))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("model down");
    }
}
