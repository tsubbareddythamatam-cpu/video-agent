package com.subba.videoagent.event;

import com.subba.videoagent.model.VideoJob;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EventPublisherTest {

    private static VideoJob job() {
        VideoJob job = new VideoJob("Shiva topic");
        job.setId("job-9");
        job.setStatus(VideoJob.Status.WAITING_APPROVAL);
        job.setEstimatedCostInr(12.5);
        job.setFlowCreditsUsed(10);
        return job;
    }

    @Test
    void pipelineEventConstantsAndAccessors() {
        PipelineEvent event = new PipelineEvent("e1", "JOB_CREATED", "j1",
                Instant.parse("2026-12-07T00:00:00Z"), Map.of("k", "v"));
        assertThat(event.eventId()).isEqualTo("e1");
        assertThat(event.type()).isEqualTo("JOB_CREATED");
        assertThat(event.jobId()).isEqualTo("j1");
        assertThat(event.payload()).containsEntry("k", "v");
        assertThat(PipelineEvent.TOPIC_JOBS).isEqualTo("video-factory.jobs");
        assertThat(PipelineEvent.TOPIC_COSTS).isEqualTo("video-factory.costs");
    }

    @Test
    void pipelineEventRecordEqualityAndText() {
        Instant t = Instant.parse("2026-12-07T00:00:00Z");
        PipelineEvent a = new PipelineEvent("e1", "JOB_CREATED", "j1", t, Map.of("k", "v"));
        PipelineEvent b = new PipelineEvent("e1", "JOB_CREATED", "j1", t, Map.of("k", "v"));
        PipelineEvent c = new PipelineEvent("e2", "POSTED", "j1", t, Map.of());
        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
        assertThat(a).isNotEqualTo(c);
        assertThat(a.toString()).contains("JOB_CREATED");
    }

    @Test
    void loggingPublisherAcceptsJobAndCostEvents() {
        LoggingEventPublisher publisher = new LoggingEventPublisher();
        publisher.jobEvent("JOB_CREATED", job(), Map.of("stage", "SCRIPT"));
        publisher.costEvent(job(), "ScriptAgent", 0, 10);   // log-only: must not throw
    }

    @Test
    @SuppressWarnings("unchecked")
    void kafkaPublisherSendsJobEventsToTheJobsTopic() {
        KafkaTemplate<String, PipelineEvent> kafka = mock(KafkaTemplate.class);
        when(kafka.send(anyString(), anyString(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));
        KafkaEventPublisher publisher = new KafkaEventPublisher(kafka);

        publisher.jobEvent("WAITING_APPROVAL", job(), Map.of("title", "T"));

        ArgumentCaptor<PipelineEvent> captor = ArgumentCaptor.forClass(PipelineEvent.class);
        verify(kafka).send(eq(PipelineEvent.TOPIC_JOBS), eq("job-9"), captor.capture());
        PipelineEvent sent = captor.getValue();
        assertThat(sent.type()).isEqualTo("WAITING_APPROVAL");
        assertThat(sent.jobId()).isEqualTo("job-9");
        assertThat(sent.eventId()).isNotBlank();
        assertThat(sent.payload())
                .containsEntry("title", "T")
                .containsEntry("topic", "Shiva topic")
                .containsEntry("status", "WAITING_APPROVAL");
    }

    @Test
    @SuppressWarnings("unchecked")
    void kafkaPublisherSendsCostEventsToTheCostsTopic() {
        KafkaTemplate<String, PipelineEvent> kafka = mock(KafkaTemplate.class);
        when(kafka.send(anyString(), anyString(), any()))
                .thenReturn(CompletableFuture.completedFuture(null));
        KafkaEventPublisher publisher = new KafkaEventPublisher(kafka);

        publisher.costEvent(job(), "VideoAgent", 0, 10);

        ArgumentCaptor<PipelineEvent> captor = ArgumentCaptor.forClass(PipelineEvent.class);
        verify(kafka).send(eq(PipelineEvent.TOPIC_COSTS), eq("job-9"), captor.capture());
        assertThat(captor.getValue().type()).isEqualTo("COST_RECORDED");
        assertThat(captor.getValue().payload())
                .containsEntry("agent", "VideoAgent")
                .containsEntry("flowCredits", 10)
                .containsEntry("jobCostInrTotal", 12.5);
    }

    @Test
    @SuppressWarnings("unchecked")
    void kafkaPublisherSwallowsBrokerFailures() {
        KafkaTemplate<String, PipelineEvent> kafka = mock(KafkaTemplate.class);
        when(kafka.send(anyString(), anyString(), any()))
                .thenThrow(new RuntimeException("broker down"));
        KafkaEventPublisher publisher = new KafkaEventPublisher(kafka);

        publisher.jobEvent("JOB_CREATED", job(), Map.of());   // must not throw
        publisher.costEvent(job(), "A", 0, 0);                // must not throw
    }

    @Test
    void consumerProcessesEachEventOnlyOnce() {
        JobsEventConsumer consumer = new JobsEventConsumer();
        PipelineEvent event = new PipelineEvent("evt-1", "JOB_CREATED", "j1",
                Instant.now(), Map.of());

        consumer.onJobEvent(event);
        consumer.onJobEvent(event);   // redelivery is skipped

        assertThat(consumer.processedCount()).isEqualTo(1);
    }

    @Test
    void consumerCountsDistinctEvents() {
        JobsEventConsumer consumer = new JobsEventConsumer();
        consumer.onJobEvent(new PipelineEvent("a", "JOB_CREATED", "j1", Instant.now(), Map.of()));
        consumer.onJobEvent(new PipelineEvent("b", "POSTED", "j1", Instant.now(), Map.of()));
        assertThat(consumer.processedCount()).isEqualTo(2);
    }
}
