package com.ramya.shop.reportingservice.service;

import com.ramya.shop.reportingservice.dto.execution.TestExecutionResponse;
import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportGenerationType;
import com.ramya.shop.reportingservice.enums.ReportType;
import com.ramya.shop.reportingservice.event.ExecutionCompletedEvent;
import com.ramya.shop.reportingservice.exception.InvalidExecutionEventException;
import com.ramya.shop.reportingservice.exception.ServiceUnavailableException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class AutomaticReportRegistrationService {

    private final ExecutionDataService executionDataService;

    private final ReportRegistrationService reportRegistrationService;

    private static final Set<String> AUTOMATIC_REPORT_STATUSES =
            Set.of(
                    "PASSED",
                    "FAILED",
                    "COMPLETED_WITH_ISSUES"
            );

    public void processExecutionCompletedEvent(
            ExecutionCompletedEvent event) {

        validateEvent(event);

        log.info(
                "Processing execution completed event. " +
                        "Event ID: {}, Execution ID: {}, Revision: {}",
                event.getEventId(),
                event.getExecutionId(),
                event.getExecutionRevision()
        );

        TestExecutionResponse execution =
                executionDataService.getExecutionMetadata(
                        event.getExecutionId()
                );

        if (isStaleEvent(event, execution)) {
            return;
        }

        validateCurrentExecution(event, execution);

        ExecutionReport report =
                reportRegistrationService.registerOrReuseReport(
                        execution,
                        ReportType.SUMMARY,
                        ReportGenerationType.AUTOMATIC,
                        event.getStartedBy(),
                        event.getEventId()
                );

        log.info(
                "Automatic report request processed. " +
                        "Event ID: {}, Report ID: {}, Status: {}",
                event.getEventId(),
                report.getId(),
                report.getStatus()
        );
    }

    private void validateEvent(
            ExecutionCompletedEvent event) {

        if (event == null) {
            throw new InvalidExecutionEventException(
                    "Execution completed event cannot be null"
            );
        }

        if (!StringUtils.hasText(event.getEventId())) {
            throw new InvalidExecutionEventException(
                    "Event ID is required"
            );
        }

        if (event.getExecutionId() == null
                || event.getExecutionId() <= 0) {

            throw new InvalidExecutionEventException(
                    "Invalid execution ID"
            );
        }

        if (event.getExecutionRevision() == null
                || event.getExecutionRevision() <= 0) {

            throw new InvalidExecutionEventException(
                    "Invalid execution revision"
            );
        }

        if (event.getStartedBy() == null
                || event.getStartedBy() <= 0) {

            throw new InvalidExecutionEventException(
                    "Invalid execution started-by user ID"
            );
        }

        if (event.getStatus() == null
                || !AUTOMATIC_REPORT_STATUSES.contains(
                event.getStatus())) {

            throw new InvalidExecutionEventException(
                    "Unsupported execution completion status: "
                            + event.getStatus()
            );
        }
    }

    private boolean isStaleEvent(
            ExecutionCompletedEvent event,
            TestExecutionResponse execution) {

        if (event.getExecutionRevision()
                < execution.getExecutionRevision()) {

            log.warn(
                    "Ignoring stale execution completed event. " +
                            "Event ID: {}, Execution ID: {}, " +
                            "Event revision: {}, Current revision: {}",
                    event.getEventId(),
                    event.getExecutionId(),
                    event.getExecutionRevision(),
                    execution.getExecutionRevision()
            );

            return true;
        }

        return false;
    }

    private void validateCurrentExecution(
            ExecutionCompletedEvent event,
            TestExecutionResponse execution) {

        if (event.getExecutionRevision()
                > execution.getExecutionRevision()) {

            throw new ServiceUnavailableException(
                    "Current execution revision is older " +
                            "than the event revision"
            );
        }

        executionDataService.validateExecutionRevision(
                event.getExecutionRevision(),
                execution
        );

        executionDataService.validateReportEligibility(
                execution
        );

        if (!AUTOMATIC_REPORT_STATUSES.contains(
                execution.getStatus())) {

            throw new InvalidExecutionEventException(
                    "Execution is not eligible for automatic " +
                            "report generation. Status: "
                            + execution.getStatus()
            );
        }

        if (!Objects.equals(
                event.getStatus(),
                execution.getStatus())) {

            throw new InvalidExecutionEventException(
                    "Execution status does not match " +
                            "the completion event status"
            );
        }
    }
}