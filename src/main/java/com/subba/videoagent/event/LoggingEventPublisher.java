package com.subba.videoagent.event;

import com.subba.videoagent.model.VideoJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Default EventPublisher while Kafka is off: events are only logged.
 * The pipeline behaves exactly as in Phase 1, no broker needed.
 */
@Service
@ConditionalOnProperty(name = "video-agent.kafka.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoggingEventPublisher.class);

    @Override
    public void jobEvent(String type, VideoJob job, Map<String, Object> payload) {
        log.info("EVENT {} job={} topic='{}' status={} payload={}",
                type, job.getId(), job.getTopic(), job.getStatus(), payload);
    }

    @Override
    public void costEvent(VideoJob job, String agentName, double costInr, int flowCredits) {
        log.info("COST EVENT job={} agent={} costInr={} flowCredits={}",
                job.getId(), agentName, costInr, flowCredits);
    }
}
