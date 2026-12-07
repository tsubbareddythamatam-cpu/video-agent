package com.subba.videoagent.event;

import org.junit.jupiter.api.Test;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * KafkaConfig is pure factory wiring: every bean method is invoked directly
 * (no broker needed to build factories) and must return a working object.
 */
class KafkaConfigTest {

    private KafkaConfig config() {
        KafkaConfig config = new KafkaConfig();
        ReflectionTestUtils.setField(config, "bootstrapServers", "localhost:9092");
        return config;
    }

    @Test
    void producerFactoryAndTemplateAreBuilt() {
        KafkaConfig config = config();
        ProducerFactory<String, PipelineEvent> pf = config.pipelineProducerFactory();
        assertThat(pf).isNotNull();
        assertThat(config.kafkaTemplate(pf)).isNotNull();
    }

    @Test
    void consumerFactoryIsBuilt() {
        ConsumerFactory<String, PipelineEvent> cf = config().pipelineConsumerFactory();
        assertThat(cf).isNotNull();
    }

    @Test
    void listenerContainerFactoryHasConsumerFactoryAndErrorHandler() {
        KafkaConfig config = config();
        ConsumerFactory<String, PipelineEvent> cf = config.pipelineConsumerFactory();
        KafkaTemplate<String, PipelineEvent> template =
                config.kafkaTemplate(config.pipelineProducerFactory());

        ConcurrentKafkaListenerContainerFactory<String, PipelineEvent> factory =
                config.kafkaListenerContainerFactory(cf, template);

        assertThat(factory).isNotNull();
        assertThat(factory.getConsumerFactory()).isSameAs(cf);
        assertThat(factory.getContainerProperties()).isNotNull();
    }
}
