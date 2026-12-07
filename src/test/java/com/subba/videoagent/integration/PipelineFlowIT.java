package com.subba.videoagent.integration;

import com.jayway.jsonpath.JsonPath;
import com.subba.videoagent.support.ChatClientMocks;
import com.subba.videoagent.support.TestMedia;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end HTTP flow with the REAL pipeline, services and agents — only
 * the AI providers are stubbed (one canned ChatClient reply that satisfies
 * the QC, copyright and metadata parsers in sequence, served through the
 * real Gemini adapter + ProviderManagerService failover chain).
 *
 * A real ffmpeg test clip is dropped into work/inbox/ exactly like the
 * owner does after generating in Google Flow, so VideoAgent picks it up.
 */
@SpringBootTest(properties = {
        "spring.ai.google.genai.api-key=test-key-not-a-real-secret",
        "video-agent.kafka.enabled=false",
        "video-agent.daily-budget-inr=0"
})
@AutoConfigureMockMvc
class PipelineFlowIT {

    /** One reply that every ChatClient-based agent can parse. */
    static final String CANNED =
            "PASS\n"
            + "LOW\n"
            + "TOPIC: Shiva Test\n"
            + "TITLE: Test Title #shorts\n"
            + "DESCRIPTION: Desc\n"
            + "TAGS: a, b, c";

    private static final Path WORK_DIR = createTempDir();

    private static Path createTempDir() {
        try {
            return Files.createTempDirectory("video-agent-flow-it");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void workDir(DynamicPropertyRegistry registry) {
        registry.add("video-agent.work-dir", WORK_DIR::toString);
    }

    @TestConfiguration
    static class StubAiConfig {
        @Bean
        @Primary
        ChatClient.Builder stubChatClientBuilder() {
            return ChatClientMocks.returning(CANNED).builder();
        }
    }

    @Autowired
    MockMvc mvc;

    @BeforeEach
    void dropClipInTheInbox() throws Exception {
        Assumptions.assumeTrue(TestMedia.ffmpegAvailable(),
                "ffmpeg is required for the QC/metadata frame steps");
        TestMedia.createClip(WORK_DIR.resolve("inbox").resolve("shiva-test.mp4"));
    }

    @Test
    void fullFlowRunToApprovalGateThenApprove() throws Exception {
        MvcResult run = mvc.perform(post("/api/pipeline/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topic\":\"Shiva Test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobId").isString())
                .andReturn();
        String jobId = JsonPath.read(run.getResponse().getContentAsString(), "$.jobId");

        mvc.perform(get("/api/pipeline/" + jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING_APPROVAL"))
                .andExpect(jsonPath("$.title").value("Test Title #shorts"))
                .andExpect(jsonPath("$.copyrightRisk").value("MEDIUM"));

        mvc.perform(post("/api/pipeline/" + jobId + "/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mvc.perform(get("/api/dashboard/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalJobs").isNumber())
                .andExpect(jsonPath("$.registeredAgents").isNumber())
                .andExpect(jsonPath("$.jobsByStatus.APPROVED").value(1));

        mvc.perform(get("/api/dashboard/approvals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void runWithoutAClipPausesAtPrompted() throws Exception {
        MvcResult run = mvc.perform(post("/api/pipeline/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"topic\":\"No Clip Topic\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String jobId = JsonPath.read(run.getResponse().getContentAsString(), "$.jobId");

        mvc.perform(get("/api/pipeline/" + jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROMPTED"))
                .andExpect(jsonPath("$.error").isString());
    }

    @Test
    void researchEndpointRunsTheWholeChain() throws Exception {
        mvc.perform(post("/api/pipeline/research")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"niche\":\"Shiva devotional shorts\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedTopic").value("Shiva Test"))
                .andExpect(jsonPath("$.compliancePassed").value(true))
                .andExpect(jsonPath("$.brief").isString());
    }
}
