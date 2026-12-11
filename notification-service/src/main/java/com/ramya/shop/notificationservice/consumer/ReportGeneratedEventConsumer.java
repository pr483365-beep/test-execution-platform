package com.ramya.shop.notificationservice.consumer;

import com.ramya.shop.notificationservice.event.ReportGeneratedEvent;
import com.ramya.shop.notificationservice.service.ExecutionCompletionNotificationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class ReportGeneratedEventConsumer {

    private final ExecutionCompletionNotificationService
            executionCompletionNotificationService;

    @KafkaListener(
            topics = "report-generated",
            groupId = "notification-report-group",
            containerFactory =
                    "reportGeneratedKafkaListenerContainerFactory"
    )
    public void consumeReportGeneratedEvent(
            ReportGeneratedEvent event) {

        log.info(
                "Report generated event received. Report ID: {}",
                event == null ? null : event.reportId()
        );

        executionCompletionNotificationService
                .processReportGeneratedEvent(event);

        log.info(
                "Report generated event processed successfully"
        );
    }
}