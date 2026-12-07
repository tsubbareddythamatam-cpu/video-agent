package com.subba.videoagent.event;

import com.subba.videoagent.model.VideoJob;

import java.util.Map;

/**
 * EVENT BUS FACADE — PipelineService publishes through this interface only.
 * Two implementations, chosen by video-agent.kafka.enabled:
 *   false (default) -> LoggingEventPublisher (just logs; app needs no broker)
 *   true            -> KafkaEventPublisher (topics video-factory.jobs / .costs)
 */
public interface EventPublisher {

    /** A job lifecycle event (goes to the jobs topic). */
    void jobEvent(String type, VideoJob job, Map<String, Object> payload);

    /** A cost event (goes to the costs topic). */
    void costEvent(VideoJob job, String agentName, double costInr, int flowCredits);
}
