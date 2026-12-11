package com.ramya.shop.reportingservice.event;

import com.ramya.shop.reportingservice.worker.ReportGenerationWorker;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("local")
class ReportRegisteredEventListenerIT {

    @Autowired
    private ApplicationEventPublisher applicationEventPublisher;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private ReportGenerationWorker reportGenerationWorker;

    private static final Long REPORT_ID = 101L;

    @Test
    void shouldSubmitReportOnlyAfterTransactionCommit() {

        when(reportGenerationWorker.trySubmitReport(REPORT_ID))
                .thenReturn(true);

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {

            applicationEventPublisher.publishEvent(
                    new ReportRegisteredEvent(REPORT_ID)
            );

            verify(reportGenerationWorker, never())
                    .trySubmitReport(REPORT_ID);
        });

        verify(reportGenerationWorker, times(1))
                .trySubmitReport(REPORT_ID);
    }

    @Test
    void shouldNotSubmitReportWhenTransactionRollsBack() {

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {

            applicationEventPublisher.publishEvent(
                    new ReportRegisteredEvent(REPORT_ID)
            );

            status.setRollbackOnly();
        });

        verify(reportGenerationWorker, never())
                .trySubmitReport(REPORT_ID);
    }

    @Test
    void shouldNotSubmitReportWhenTransactionThrowsException() {

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        assertThrows(
                IllegalStateException.class,
                () -> transactionTemplate.executeWithoutResult(status -> {

                    applicationEventPublisher.publishEvent(
                            new ReportRegisteredEvent(REPORT_ID)
                    );

                    throw new IllegalStateException(
                            "Simulated transaction failure"
                    );
                })
        );

        verify(reportGenerationWorker, never())
                .trySubmitReport(REPORT_ID);
    }

    @Test
    void shouldNotSubmitReportWhenNoTransactionExists() {

        applicationEventPublisher.publishEvent(
                new ReportRegisteredEvent(REPORT_ID)
        );

        verify(reportGenerationWorker, never())
                .trySubmitReport(REPORT_ID);
    }



}