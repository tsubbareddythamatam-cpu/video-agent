package com.subba.videoagent.agent;

import com.subba.videoagent.model.VideoJob;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * PostingAgent's live paths (OAuth browser sign-in, YouTube upload, Meta
 * Graph API) cannot run in a test JVM — they are excluded from the JaCoCo
 * gate (see TESTING.md). What IS covered here: every guard branch and the
 * full Instagram two-step publish flow against a mocked RestClient.
 */
class PostingAgentTest {

    @TempDir
    Path workDir;

    private PostingAgent agent(String token, String userId, String secrets) {
        return new PostingAgent(token, userId, secrets, workDir.toString());
    }

    private static VideoJob job(Path video) {
        VideoJob job = new VideoJob("Shiva");
        job.setTitle("A Title");
        job.setDescription("A description");
        job.setTags("shiva, mahadev");
        job.setVideoFile(video);
        return job;
    }

    @Test
    void nameIsStable() {
        assertThat(agent("", "", "nope.json").name()).isEqualTo("PostingAgent");
    }

    @Test
    void missingClientSecretsStopsTheRunWithSetupInstructions() {
        PostingAgent agent = agent("tok", "123", workDir.resolve("absent.json").toString());

        assertThatThrownBy(() -> agent.run(job(workDir.resolve("v.mp4"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("client_secrets.json not found")
                .hasMessageContaining("Desktop app");
    }

    @Test
    void corruptClientSecretsIsWrappedAsUploadFailure() throws Exception {
        Path secrets = workDir.resolve("client_secrets.json");
        Files.writeString(secrets, "this is not json");
        PostingAgent agent = agent("tok", "123", secrets.toString());

        assertThatThrownBy(() -> agent.run(job(workDir.resolve("v.mp4"))))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("YouTube upload failed");
    }

    @Test
    void instagramWithoutTokenIsRejected() throws Exception {
        Path video = Files.write(workDir.resolve("clip.mp4"), new byte[]{1});
        PostingAgent agent = agent("  ", "123", "unused.json");

        assertThatThrownBy(() ->
                ReflectionTestUtils.invokeMethod(agent, "postToInstagram", job(video)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("INSTAGRAM_ACCESS_TOKEN is not set");
    }

    @Test
    void instagramPublishesContainerThenMedia() throws Exception {
        Path video = Files.write(workDir.resolve("clip.mp4"), new byte[]{1, 2});
        PostingAgent agent = agent("token-123", "user-42", "unused.json");

        RestClient restClient = mock(RestClient.class);
        RestClient.RequestBodyUriSpec uriSpec = mock(RestClient.RequestBodyUriSpec.class);
        RestClient.RequestBodySpec bodySpec = mock(RestClient.RequestBodySpec.class);
        RestClient.ResponseSpec response = mock(RestClient.ResponseSpec.class);
        when(restClient.post()).thenReturn(uriSpec);
        when(uriSpec.uri(anyString(), anyString())).thenReturn(bodySpec);
        doReturn(bodySpec).when(bodySpec).body(any(Object.class));
        when(bodySpec.retrieve()).thenReturn(response);
        when(response.body(Map.class))
                .thenReturn(Map.of("id", "creation-1"))
                .thenReturn(Map.of("id", "reel-9"));

        try (var mocked = mockStatic(RestClient.class)) {
            mocked.when(RestClient::create).thenReturn(restClient);

            Object url = ReflectionTestUtils.invokeMethod(agent, "postToInstagram", job(video));

            assertThat(url).isEqualTo("https://www.instagram.com/reel/reel-9/");
            verify(restClient, times(2)).post();
        }
    }
}
