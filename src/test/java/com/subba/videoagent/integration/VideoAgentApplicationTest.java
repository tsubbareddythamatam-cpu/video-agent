package com.subba.videoagent.integration;

import com.subba.videoagent.service.AgentRegistry;
import com.subba.videoagent.service.PipelineService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Smoke test: the whole application context boots with the real beans
 * (a throwaway Gemini key, a temp work dir, Kafka off, free-only budget).
 * No provider is ever called — this only proves the wiring is sound.
 */
@SpringBootTest(properties = {
        "spring.ai.google.genai.api-key=test-key-not-a-real-secret",
        "video-agent.kafka.enabled=false",
        "video-agent.daily-budget-inr=0"
})
class VideoAgentApplicationTest {

    private static final Path WORK_DIR = createTempDir();

    private static Path createTempDir() {
        try {
            return Files.createTempDirectory("video-agent-context-test");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void workDir(DynamicPropertyRegistry registry) {
        registry.add("video-agent.work-dir", WORK_DIR::toString);
    }

    @Autowired
    ApplicationContext context;

    @Test
    void contextLoadsWithTheWholeFactoryWired() {
        assertThat(context.getBean(PipelineService.class)).isNotNull();
        AgentRegistry registry = context.getBean(AgentRegistry.class);
        assertThat(registry.count()).isGreaterThanOrEqualTo(21);
        assertThat(registry.health("ScriptAgent")).isEqualTo("UP");
    }
}
