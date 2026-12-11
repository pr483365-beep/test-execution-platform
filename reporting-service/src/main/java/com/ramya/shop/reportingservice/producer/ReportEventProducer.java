package com.ramya.shop.reportingservice.producer;

import com.ramya.shop.reportingservice.event.ReportGeneratedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportEventProducer {

    private final KafkaTemplate<Object, Object> kafkaTemplate;

    private static final String REPORT_GENERATED_TOPIC =
            "report-generated";

    public void publishReportGeneratedEvent(
            ReportGeneratedEvent event) {

        String key = String.valueOf(event.reportId());

        kafkaTemplate.send(
                REPORT_GENERATED_TOPIC,
                key,
                event
        ).whenComplete((result, exception) -> {

            if (exception != null) {

                log.error(
                        "Failed to publish report generated event. " +
                                "Event ID: {}, Report ID: {}",
                        event.eventId(),
                        event.reportId(),
                        exception
                );

            } else {

                log.info(
                        "Report generated event published. " +
                                "Report ID: {}, Partition: {}, Offset: {}",
                        event.reportId(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset()
                );
            }
        });
    }
}