package com.ramya.shop.reportingservice.event;

import com.ramya.shop.reportingservice.worker.ReportGenerationWorker;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportRegisteredEventListenerTest {

    @Mock
    private ReportGenerationWorker reportGenerationWorker;

    @InjectMocks
    private ReportRegisteredEventListener eventListener;

    private static final Long REPORT_ID = 101L;

    @Test
    void shouldSubmitReportSuccessfully() {

        ReportRegisteredEvent event =
                new ReportRegisteredEvent(REPORT_ID);

        when(reportGenerationWorker.trySubmitReport(REPORT_ID))
                .thenReturn(true);

        assertDoesNotThrow(() ->
                eventListener.handleReportRegistered(event)
        );

        verify(reportGenerationWorker, times(1))
                .trySubmitReport(REPORT_ID);
    }

    @Test
    void shouldHandleSkippedReportSubmission() {

        ReportRegisteredEvent event =
                new ReportRegisteredEvent(REPORT_ID);

        when(reportGenerationWorker.trySubmitReport(REPORT_ID))
                .thenReturn(false);

        assertDoesNotThrow(() ->
                eventListener.handleReportRegistered(event)
        );

        verify(reportGenerationWorker, times(1))
                .trySubmitReport(REPORT_ID);
    }

    @Test
    void shouldHandleUnexpectedSubmissionException() {

        ReportRegisteredEvent event =
                new ReportRegisteredEvent(REPORT_ID);

        when(reportGenerationWorker.trySubmitReport(REPORT_ID))
                .thenThrow(
                        new IllegalStateException(
                                "Executor unavailable"
                        )
                );

        assertDoesNotThrow(() ->
                eventListener.handleReportRegistered(event)
        );

        verify(reportGenerationWorker, times(1))
                .trySubmitReport(REPORT_ID);
    }
}