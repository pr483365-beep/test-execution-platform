package com.ramya.shop.reportingservice.config;

import com.ramya.shop.reportingservice.exception.ExecutionNotFoundException;
import com.ramya.shop.reportingservice.exception.InvalidExecutionEventException;
import com.ramya.shop.reportingservice.exception.InvalidExecutionStateException;

import lombok.RequiredArgsConstructor;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.Serializer;
import org.apache.kafka.common.serialization.StringSerializer;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;

import org.springframework.kafka.support.serializer.DelegatingByTypeSerializer;
import org.springframework.kafka.support.serializer.DeserializationException;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;

import org.springframework.util.backoff.FixedBackOff;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@Configuration
@RequiredArgsConstructor
public class ReportKafkaConfig {

    private final ReportKafkaProperties reportKafkaProperties;

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Bean
    public ProducerFactory<Object, Object> kafkaProducerFactory() {

        Map<String, Object> properties = new HashMap<>();

        properties.put(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                bootstrapServers
        );

        properties.put(
                ProducerConfig.ACKS_CONFIG,
                "all"
        );

        properties.put(
                ProducerConfig.RETRIES_CONFIG,
                3
        );

        properties.put(
                ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG,
                true
        );

        Map<Class<?>, Serializer<?>> keySerializers =
                new LinkedHashMap<>();

        keySerializers.put(
                String.class,
                new StringSerializer()
        );

        keySerializers.put(
                byte[].class,
                new ByteArraySerializer()
        );

        Map<Class<?>, Serializer<?>> valueSerializers =
                new LinkedHashMap<>();

        valueSerializers.put(
                byte[].class,
                new ByteArraySerializer()
        );

        valueSerializers.put(
                Object.class,
                new JacksonJsonSerializer<>()
        );

        return new DefaultKafkaProducerFactory<>(
                properties,
                new DelegatingByTypeSerializer(keySerializers),
                new DelegatingByTypeSerializer(
                        valueSerializers,
                        true
                )
        );
    }

    @Bean
    public KafkaTemplate<Object, Object> kafkaTemplate(
            ProducerFactory<Object, Object> kafkaProducerFactory) {

        return new KafkaTemplate<>(kafkaProducerFactory);
    }

    @Bean
    public DeadLetterPublishingRecoverer deadLetterPublishingRecoverer(
            KafkaTemplate<Object, Object> kafkaTemplate) {

        DeadLetterPublishingRecoverer recoverer =
                new DeadLetterPublishingRecoverer(
                        kafkaTemplate,
                        (record, exception) ->
                                new TopicPartition(
                                        record.topic() + ".DLT",
                                        -1
                                )
                );

        recoverer.setFailIfSendResultIsError(true);

        recoverer.setWaitForSendResultTimeout(
                Duration.ofSeconds(30)
        );

        return recoverer;
    }

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(
            DeadLetterPublishingRecoverer recoverer) {

        FixedBackOff fixedBackOff = new FixedBackOff(
                reportKafkaProperties.getRetryIntervalMs(),
                reportKafkaProperties.getMaxRetries()
        );

        DefaultErrorHandler errorHandler =
                new DefaultErrorHandler(
                        recoverer,
                        fixedBackOff
                );

        errorHandler.addNotRetryableExceptions(
                InvalidExecutionEventException.class,
                ExecutionNotFoundException.class,
                InvalidExecutionStateException.class,
                DeserializationException.class
        );

        return errorHandler;
    }
}