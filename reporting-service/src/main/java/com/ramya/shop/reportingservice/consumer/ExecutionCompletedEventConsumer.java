package com.ramya.shop.reportingservice.consumer;

import com.ramya.shop.reportingservice.event.ExecutionCompletedEvent;
import com.ramya.shop.reportingservice.service.AutomaticReportRegistrationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExecutionCompletedEventConsumer {

    private final AutomaticReportRegistrationService
            automaticReportRegistrationService;

    @KafkaListener(
            topics = "execution-completed"
    )
    public void consumeExecutionCompletedEvent(
            ExecutionCompletedEvent event) {

        log.info(
                "Execution completed event received. " +
                        "Event ID: {}, Execution ID: {}",
                event == null ? null : event.getEventId(),
                event == null ? null : event.getExecutionId()
        );

        automaticReportRegistrationService
                .processExecutionCompletedEvent(event);

        log.info(
                "Execution completed event processed successfully"
        );
    }
}