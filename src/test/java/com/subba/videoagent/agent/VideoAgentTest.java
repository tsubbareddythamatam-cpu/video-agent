package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VideoAgentTest {

    @TempDir
    Path workDir;

    private VideoAgent agent() throws Exception {
        return new VideoAgent(workDir.toString());
    }

    private static VideoJob promptedJob(String topic) {
        VideoJob job = new VideoJob(topic);
        job.setVideoPrompt("the generation prompt");
        job.setStatus(VideoJob.Status.PROMPTED);
        return job;
    }

    @Test
    void nameIsStable() throws Exception {
        assertThat(agent().name()).isEqualTo("VideoAgent");
    }

    @Test
    void constructorCreatesPromptsAndInboxDirs() throws Exception {
        agent();
        assertThat(workDir.resolve("prompts")).isDirectory();
        assertThat(workDir.resolve("inbox")).isDirectory();
    }

    @Test
    void missingClipSavesPromptAndThrowsWithInstructions() throws Exception {
        VideoJob job = promptedJob("Shiva opens his eyes");

        assertThatThrownBy(() -> agent().run(job))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("shiva-opens-his-eyes.mp4")
                .hasMessageContaining("resume");

        Path saved = workDir.resolve("prompts").resolve("shiva-opens-his-eyes-prompt.txt");
        assertThat(saved).exists();
        assertThat(Files.readString(saved)).isEqualTo("the generation prompt");
        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.PROMPTED);
        assertThat(job.getVideoFile()).isNull();
    }

    @Test
    void droppedInClipIsPickedUp() throws Exception {
        VideoAgent agent = agent();
        Files.write(workDir.resolve("inbox").resolve("shiva-opens-his-eyes.mp4"),
                new byte[]{1, 2, 3});
        VideoJob job = promptedJob("Shiva opens his eyes");

        agent.run(job);

        assertThat(job.getStatus()).isEqualTo(VideoJob.Status.VIDEO_READY);
        assertThat(job.getVideoFile())
                .isEqualTo(workDir.resolve("inbox").resolve("shiva-opens-his-eyes.mp4"));
    }

    @Test
    void topicIsSlugifiedForFileNames() throws Exception {
        VideoJob job = promptedJob("Durga!! Maa  2026");

        assertThatThrownBy(() -> agent().run(job)).isInstanceOf(IllegalStateException.class);
        assertThat(workDir.resolve("prompts").resolve("durga-maa-2026-prompt.txt")).exists();
    }
}
