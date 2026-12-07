package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import com.subba.videoagent.provider.ProviderManagerService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class RepurposeAgentTest {

    @TempDir
    Path workDir;

    private final ProviderManagerService providers = mock(ProviderManagerService.class);

    private RepurposeAgent agent() throws Exception {
        return new RepurposeAgent(providers, workDir.toString());
    }

    private static VideoJob jobWithScript() {
        VideoJob job = new VideoJob("Shiva topic");
        job.setId("job-7");
        job.setTitle("A Title");
        job.setScript("the script");
        return job;
    }

    @Test
    void nameIsStable() throws Exception {
        assertThat(agent().name()).isEqualTo("RepurposeAgent");
    }

    @Test
    void repurposeReturnsAndSavesThePack() throws Exception {
        when(providers.chat(anyString(), anyString()))
                .thenReturn("COMMUNITY POST: hello\nHOOK 1: h1");
        VideoJob job = jobWithScript();

        String doc = agent().repurpose(job);

        assertThat(doc).startsWith("# Repurpose pack — Shiva topic").contains("COMMUNITY POST: hello");
        Path saved = workDir.resolve("repurpose").resolve("job-7.md");
        assertThat(saved).exists();
        assertThat(Files.readString(saved)).isEqualTo(doc);
    }

    @Test
    void jobWithoutIdSavesAsJobMd() throws Exception {
        when(providers.chat(anyString(), anyString())).thenReturn("pack");
        VideoJob job = jobWithScript();
        job.setId(null);

        agent().repurpose(job);

        assertThat(workDir.resolve("repurpose").resolve("job.md")).exists();
    }

    @Test
    void packFilePointsIntoTheRepurposeDir() throws Exception {
        assertThat(agent().packFile("abc"))
                .isEqualTo(workDir.resolve("repurpose").resolve("abc.md"));
    }

    @Test
    void missingScriptIsRejected() throws Exception {
        VideoJob job = new VideoJob("No script yet");
        assertThatThrownBy(() -> agent().repurpose(job))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no script yet");
        verifyNoInteractions(providers);
    }

    @Test
    void unwritablePackFileFails() throws Exception {
        RepurposeAgent agent = agent();
        // a directory where the pack file should be written
        Files.createDirectory(workDir.resolve("repurpose").resolve("job-7.md"));
        when(providers.chat(anyString(), anyString())).thenReturn("pack");

        assertThatThrownBy(() -> agent.repurpose(jobWithScript()))
                .isInstanceOf(java.io.UncheckedIOException.class);
    }

    @Test
    void runDelegatesToRepurpose() throws Exception {
        when(providers.chat(anyString(), anyString())).thenReturn("pack");
        agent().run(jobWithScript());
        assertThat(workDir.resolve("repurpose").resolve("job-7.md")).exists();
    }
}
