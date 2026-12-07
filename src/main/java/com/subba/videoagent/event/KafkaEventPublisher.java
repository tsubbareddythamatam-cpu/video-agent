package com.subba.videoagent.event;

import com.subba.videoagent.model.VideoJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Kafka-backed EventPublisher, active only when
 * video-agent.kafka.enabled=true. Sends are fire-and-forget with a failure
 * log: a broker hiccup must never break the pipeline itself.
 */
@Service
@ConditionalOnProperty(name = "video-agent.kafka.enabled", havingValue = "true")
public class KafkaEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaEventPublisher.class);

    private final KafkaTemplate<String, PipelineEvent> kafka;

    public KafkaEventPublisher(KafkaTemplate<String, PipelineEvent> kafka) {
        this.kafka = kafka;
    }

    @Override
    public void jobEvent(String type, VideoJob job, Map<String, Object> payload) {
        Map<String, Object> full = new LinkedHashMap<>(payload);
        full.put("topic", job.getTopic());
        full.put("status", job.getStatus().name());
        send(PipelineEvent.TOPIC_JOBS, job, new PipelineEvent(
                UUID.randomUUID().toString(), type, job.getId(), Instant.now(), full));
    }

    @Override
    public void costEvent(VideoJob job, String agentName, double costInr, int flowCredits) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("topic", job.getTopic());
        payload.put("agent", agentName);
        payload.put("costInr", costInr);
        payload.put("flowCredits", flowCredits);
        payload.put("jobCostInrTotal", job.getEstimatedCostInr());
        payload.put("jobFlowCreditsTotal", job.getFlowCreditsUsed());
        send(PipelineEvent.TOPIC_COSTS, job, new PipelineEvent(
                UUID.randomUUID().toString(), "COST_RECORDED", job.getId(), Instant.now(), payload));
    }

    private void send(String topic, VideoJob job, PipelineEvent event) {
        try {
            kafka.send(topic, job.getId(), event);
        } catch (RuntimeException e) {
            log.warn("Could not publish {} to {}: {}", event.type(), topic, e.getMessage());
        }
    }
}
