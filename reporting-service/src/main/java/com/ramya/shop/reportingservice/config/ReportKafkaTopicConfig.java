package com.ramya.shop.reportingservice.config;

import org.apache.kafka.clients.admin.NewTopic;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class ReportKafkaTopicConfig {

    @Bean
    public NewTopic executionCompletedDeadLetterTopic() {

        return TopicBuilder
                .name("execution-completed.DLT")
                .partitions(1)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic reportGeneratedTopic() {

        return TopicBuilder
                .name("report-generated")
                .partitions(1)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic reportGeneratedDeadLetterTopic() {

        return TopicBuilder
                .name("report-generated.DLT")
                .partitions(1)
                .replicas(1)
                .build();
    }

}