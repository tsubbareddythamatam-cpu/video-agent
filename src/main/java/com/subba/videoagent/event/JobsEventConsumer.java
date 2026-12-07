package com.subba.videoagent.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sample consumer for the jobs topic — the pattern every future consumer
 * (dashboard feed, analytics collector) should copy:
 *
 * IDEMPOTENT: each PipelineEvent carries a unique eventId; ids already
 * seen are skipped, so an at-least-once redelivery never double-processes.
 * Poison records are retried twice and then dead-lettered to
 * "video-factory.jobs.DLT" by the container factory (see KafkaConfig).
 *
 * This sample only logs; a real consumer would update a read model here.
 */
@Component
@ConditionalOnProperty(name = "video-agent.kafka.enabled", havingValue = "true")
public class JobsEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(JobsEventConsumer.class);

    private final Set<String> processedEventIds = ConcurrentHashMap.newKeySet();

    @KafkaListener(topics = PipelineEvent.TOPIC_JOBS, groupId = "video-agent")
    public void onJobEvent(PipelineEvent event) {
        if (!processedEventIds.add(event.eventId())) {
            log.info("Duplicate event {} skipped (idempotent consumer)", event.eventId());
            return;
        }
        log.info("JOB EVENT {} job={} at {} payload={}",
                event.type(), event.jobId(), event.timestamp(), event.payload());
    }

    /** How many distinct events this consumer has processed (for tests/debug). */
    public int processedCount() { return processedEventIds.size(); }
}
