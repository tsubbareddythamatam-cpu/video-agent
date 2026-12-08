package com.subba.videoagent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Video Agent Pipeline — AI Video Factory (Phases 1–3 complete)
 * -------------------------------------------------------------
 * topic -> ScriptAgent -> PromptAgent -> VideoAgent -> QcAgent
 *       -> CopyrightCheckAgent -> MetadataAgent (+ ABTestAgent variants)
 *       -> ApprovalAgent gate -> PostingAgent (YouTube + Instagram)
 * Around the pipeline: provider failover (Gemini/OpenAI/Claude/DeepSeek/
 * Ollama), a research chain (Trend -> Topic -> Research -> FactCheck ->
 * Compliance), cost control + budget guard, Kafka events (optional),
 * job checkpoints, dashboard + analytics + learning + community APIs.
 *
 * Run:  mvn spring-boot:run
 * Call: POST http://localhost:8080/api/pipeline/run   { "topic": "Shiva opens his eyes" }
 */
@SpringBootApplication
@EnableScheduling
public class VideoAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(VideoAgentApplication.class, args);
    }
}
