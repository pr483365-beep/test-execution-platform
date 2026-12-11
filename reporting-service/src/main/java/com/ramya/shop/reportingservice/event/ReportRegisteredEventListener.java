package com.ramya.shop.reportingservice.event;

import com.ramya.shop.reportingservice.worker.ReportGenerationWorker;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class ReportRegisteredEventListener {

    private final ReportGenerationWorker reportGenerationWorker;

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void handleReportRegistered(
            ReportRegisteredEvent event) {

        Long reportId = event.reportId();

        try {

            boolean submitted =
                    reportGenerationWorker.trySubmitReport(
                            reportId
                    );

            if (submitted) {

                log.info(
                        "Immediate report submission successful. "
                                + "Report ID: {}",
                        reportId
                );

            } else {

                log.debug(
                        "Immediate report submission skipped. "
                                + "Report ID: {}",
                        reportId
                );
            }

        } catch (Exception exception) {

            log.error(
                    "Immediate report submission failed. "
                            + "Scheduler can recover pending report. "
                            + "Report ID: {}",
                    reportId,
                    exception
            );
        }
    }
}