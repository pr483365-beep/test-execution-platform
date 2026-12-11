package com.ramya.shop.executionservice.producer;

import com.ramya.shop.executionservice.event.ExecutionStartedEvent;
import com.ramya.shop.executionservice.event.ExecutionCompletedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExecutionEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    private static final String EXECUTION_STARTED_TOPIC =
            "execution-started";

    private static final String EXECUTION_COMPLETED_TOPIC =
            "execution-completed";

    public void publishExecutionStartedEvent(
            ExecutionStartedEvent event) {

        publishEvent(
                EXECUTION_STARTED_TOPIC,
                event.getExecutionId(),
                event
        );
    }

    public void publishExecutionCompletedEvent(
            ExecutionCompletedEvent event) {

        publishEvent(
                EXECUTION_COMPLETED_TOPIC,
                event.getExecutionId(),
                event
        );
    }

    private void publishEvent(
            String topic,
            Long executionId,
            Object event) {

        String key = String.valueOf(executionId);

        kafkaTemplate.send(topic, key, event)
                .whenComplete((result, exception) -> {

                    if (exception != null) {

                        log.error(
                                "Failed to publish event. Topic: {}, Execution ID: {}",
                                topic,
                                executionId,
                                exception
                        );

                    } else {

                        log.info(
                                "Event published successfully. Topic: {}, Execution ID: {}, Partition: {}, Offset: {}",
                                topic,
                                executionId,
                                result.getRecordMetadata().partition(),
                                result.getRecordMetadata().offset()
                        );
                    }
                });
    }
}