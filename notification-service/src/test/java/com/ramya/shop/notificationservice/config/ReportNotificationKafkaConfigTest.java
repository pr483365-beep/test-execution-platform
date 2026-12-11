package com.ramya.shop.notificationservice.config;

import com.ramya.shop.notificationservice.event.ReportGeneratedEvent;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;

import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JacksonJsonDeserializer;

import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReportNotificationKafkaConfigTest {

    private ReportNotificationKafkaConfig config;

    @BeforeEach
    void setUp() {

        config = new ReportNotificationKafkaConfig();

        ReflectionTestUtils.setField(
                config,
                "bootstrapServers",
                "localhost:9092"
        );
    }

    private ConcurrentKafkaListenerContainerFactory<Object, Object>
    createFactory() {

        return config.reportGeneratedKafkaListenerContainerFactory(
                mock(DefaultErrorHandler.class)
        );
    }

    private Map<String, Object> getProperties() {

        return createFactory()
                .getConsumerFactory()
                .getConfigurationProperties();
    }

    @Test
    void shouldConfigureBootstrapServers() {

        assertEquals(
                "localhost:9092",
                getProperties().get(
                        ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG
                )
        );
    }

    @Test
    void shouldConfigureCorrectConsumerGroup() {

        assertEquals(
                "notification-report-group",
                getProperties().get(
                        ConsumerConfig.GROUP_ID_CONFIG
                )
        );
    }

    @Test
    void shouldDisableAutoCommit() {

        assertEquals(
                false,
                getProperties().get(
                        ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG
                )
        );
    }

    @Test
    void shouldConfigureEarliestOffset() {

        assertEquals(
                "earliest",
                getProperties().get(
                        ConsumerConfig.AUTO_OFFSET_RESET_CONFIG
                )
        );
    }

    @Test
    void shouldConfigureErrorHandlingDeserializers() {

        Map<String, Object> properties = getProperties();

        assertEquals(
                ErrorHandlingDeserializer.class,
                properties.get(
                        ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG
                )
        );

        assertEquals(
                ErrorHandlingDeserializer.class,
                properties.get(
                        ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG
                )
        );
    }

    @Test
    void shouldConfigureDelegateDeserializers() {

        Map<String, Object> properties = getProperties();

        assertEquals(
                StringDeserializer.class,
                properties.get(
                        "spring.deserializer.key.delegate.class"
                )
        );

        assertEquals(
                JacksonJsonDeserializer.class,
                properties.get(
                        "spring.deserializer.value.delegate.class"
                )
        );
    }

    @Test
    void shouldConfigureCorrectEventType() {

        assertEquals(
                ReportGeneratedEvent.class.getName(),
                getProperties().get(
                        "spring.json.value.default.type"
                )
        );
    }

    @Test
    void shouldDisableProducerTypeHeaders() {

        assertEquals(
                false,
                getProperties().get(
                        "spring.json.use.type.headers"
                )
        );
    }

    @Test
    void shouldConfigureTrustedPackage() {

        assertEquals(
                "com.ramya.shop.notificationservice.event",
                getProperties().get(
                        "spring.json.trusted.packages"
                )
        );
    }

    @Test
    void shouldConfigureRecordAcknowledgement() {

        assertEquals(
                ContainerProperties.AckMode.RECORD,
                createFactory()
                        .getContainerProperties()
                        .getAckMode()
        );
    }
}