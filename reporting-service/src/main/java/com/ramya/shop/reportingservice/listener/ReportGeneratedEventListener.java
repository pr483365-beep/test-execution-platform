package com.ramya.shop.reportingservice.listener;

import com.ramya.shop.reportingservice.event.ReportGeneratedEvent;
import com.ramya.shop.reportingservice.producer.ReportEventProducer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class ReportGeneratedEventListener {

    private final ReportEventProducer reportEventProducer;

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void handleReportGeneratedEvent(
            ReportGeneratedEvent event) {

        try {

            reportEventProducer
                    .publishReportGeneratedEvent(event);

        } catch (RuntimeException exception) {

            log.error(
                    "Unable to publish committed report event. " +
                            "Report ID: {}",
                    event.reportId(),
                    exception
            );
        }
    }
}