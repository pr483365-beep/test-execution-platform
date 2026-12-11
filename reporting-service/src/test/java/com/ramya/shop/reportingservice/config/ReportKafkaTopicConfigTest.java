package com.ramya.shop.reportingservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReportKafkaTopicConfigTest {

    private final ReportKafkaTopicConfig config =
            new ReportKafkaTopicConfig();

    @Test
    void shouldCreateExecutionCompletedDeadLetterTopic() {

        NewTopic topic =
                config.executionCompletedDeadLetterTopic();

        assertEquals(
                "execution-completed.DLT",
                topic.name()
        );

        assertEquals(1, topic.numPartitions());
        assertEquals(1, topic.replicationFactor());
    }

    @Test
    void shouldCreateReportGeneratedTopic() {

        NewTopic topic =
                config.reportGeneratedTopic();

        assertEquals("report-generated", topic.name());
        assertEquals(1, topic.numPartitions());
        assertEquals(1, topic.replicationFactor());
    }

    @Test
    void shouldCreateReportGeneratedDeadLetterTopic() {

        NewTopic topic =
                config.reportGeneratedDeadLetterTopic();

        assertEquals("report-generated.DLT", topic.name());
        assertEquals(1, topic.numPartitions());
        assertEquals(1, topic.replicationFactor());
    }
}