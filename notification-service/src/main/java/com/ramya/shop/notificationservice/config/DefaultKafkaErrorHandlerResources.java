package com.ramya.shop.notificationservice.config;

import jakarta.annotation.PreDestroy;

import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;

public class DefaultKafkaErrorHandlerResources {

    private final DefaultKafkaProducerFactory<Object, Object>
            producerFactory;

    private final KafkaTemplate<Object, Object> kafkaTemplate;

    public DefaultKafkaErrorHandlerResources(
            DefaultKafkaProducerFactory<Object, Object>
                    producerFactory
    ) {

        this.producerFactory = producerFactory;

        this.kafkaTemplate =
                new KafkaTemplate<>(producerFactory);
    }

    public KafkaTemplate<Object, Object> getKafkaTemplate() {

        return kafkaTemplate;
    }

    @PreDestroy
    public void destroy() {

        kafkaTemplate.destroy();

        producerFactory.destroy();
    }
}