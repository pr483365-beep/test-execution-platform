package com.ramya.shop.notificationservice.config;

import com.ramya.shop.notificationservice.event.ReportGeneratedEvent;
import com.ramya.shop.notificationservice.exception.InvalidNotificationEventException;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;

import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.Serializer;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;

import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;

import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;

import org.springframework.kafka.support.serializer.DelegatingByTypeSerializer;
import org.springframework.kafka.support.serializer.DeserializationException;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;

import org.springframework.util.backoff.FixedBackOff;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@Configuration
public class ReportNotificationKafkaConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Bean
    public ConcurrentKafkaListenerContainerFactory<Object, Object>
    reportGeneratedKafkaListenerContainerFactory(

            @Qualifier("reportNotificationErrorHandler")
            DefaultErrorHandler errorHandler

    ) {

        Map<String, Object> properties =
                new HashMap<>();

        properties.put(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
                bootstrapServers
        );

        properties.put(
                ConsumerConfig.GROUP_ID_CONFIG,
                "notification-report-group"
        );

        properties.put(
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "earliest"
        );

        properties.put(
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG,
                false
        );

        properties.put(
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
                ErrorHandlingDeserializer.class
        );

        properties.put(
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
                ErrorHandlingDeserializer.class
        );

        properties.put(
                "spring.deserializer.key.delegate.class",
                StringDeserializer.class
        );

        properties.put(
                "spring.deserializer.value.delegate.class",
                JacksonJsonDeserializer.class
        );

        properties.put(
                "spring.json.trusted.packages",
                "com.ramya.shop.notificationservice.event"
        );

        properties.put(
                "spring.json.use.type.headers",
                false
        );

        properties.put(
                "spring.json.value.default.type",
                ReportGeneratedEvent.class.getName()
        );

        ConcurrentKafkaListenerContainerFactory<Object, Object>
                factory =
                new ConcurrentKafkaListenerContainerFactory<>();

        factory.setConsumerFactory(
                new DefaultKafkaConsumerFactory<>(properties)
        );

        factory.setCommonErrorHandler(errorHandler);

        factory.setConcurrency(1);

        factory.getContainerProperties().setAckMode(
                ContainerProperties.AckMode.RECORD
        );

        return factory;
    }

    @Bean
    public DefaultKafkaErrorHandlerResources
    reportNotificationDltResources() {

        Map<String, Object> properties =
                new HashMap<>();

        properties.put(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                bootstrapServers
        );

        properties.put(
                ProducerConfig.ACKS_CONFIG,
                "all"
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

        DefaultKafkaProducerFactory<Object, Object>
                producerFactory =
                new DefaultKafkaProducerFactory<>(

                        properties,

                        new DelegatingByTypeSerializer(
                                keySerializers
                        ),

                        new DelegatingByTypeSerializer(
                                valueSerializers,
                                true
                        )
                );

        return new DefaultKafkaErrorHandlerResources(
                producerFactory
        );
    }

    @Bean
    public DefaultErrorHandler reportNotificationErrorHandler(
            DefaultKafkaErrorHandlerResources resources
    ) {

        DeadLetterPublishingRecoverer recoverer =
                new DeadLetterPublishingRecoverer(

                        resources.getKafkaTemplate(),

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

        DefaultErrorHandler errorHandler =
                new DefaultErrorHandler(

                        recoverer,

                        new FixedBackOff(
                                5000L,
                                3L
                        )
                );

        errorHandler.addNotRetryableExceptions(

                InvalidNotificationEventException.class,

                DeserializationException.class
        );

        return errorHandler;
    }
}