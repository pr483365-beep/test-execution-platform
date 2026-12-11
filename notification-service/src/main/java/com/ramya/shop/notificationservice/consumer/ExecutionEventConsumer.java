package com.ramya.shop.notificationservice.consumer;

import com.ramya.shop.notificationservice.event.ExecutionStartedEvent;
import com.ramya.shop.notificationservice.service.NotificationService;
import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExecutionEventConsumer {

    private final NotificationService notificationService;

    @KafkaListener(topics = "execution-started")
    public void consumeExecutionStartedEvent(
            ExecutionStartedEvent event) throws MessagingException {

        log.info(
                "Execution started event received. Event ID: {}, Execution ID: {}",
                event.getEventId(),
                event.getExecutionId()
        );

        notificationService.sendExecutionStartedNotification(event);

        log.info(
                "Execution started notification sent successfully. Execution ID: {}",
                event.getExecutionId()
        );
    }
}