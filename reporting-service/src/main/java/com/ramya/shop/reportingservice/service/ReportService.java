package com.ramya.shop.reportingservice.service;

import com.ramya.shop.reportingservice.dto.ApiResponse;
import com.ramya.shop.reportingservice.dto.GenerateReportRequest;
import com.ramya.shop.reportingservice.dto.ExecutionReportResponse;
import com.ramya.shop.reportingservice.dto.execution.TestExecutionResponse;
import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportType;
import com.ramya.shop.reportingservice.enums.ReportStatus;
import com.ramya.shop.reportingservice.enums.ReportGenerationType;

import com.ramya.shop.reportingservice.exception.ReportNotFoundException;
import com.ramya.shop.reportingservice.exception.ReportRegistrationConflictException;
import com.ramya.shop.reportingservice.repository.ExecutionReportRepository;
import lombok.RequiredArgsConstructor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportService {

    private final ExecutionDataService executionDataService;

    private final ReportRegistrationService reportRegistrationService;

    private final ExecutionReportRepository executionReportRepository;

    private static final int MAX_REGISTRATION_ATTEMPTS = 3;

    private ExecutionReportResponse buildReportResponse(
            ExecutionReport report) {

        String downloadUrl = null;

        if (report.getStatus() == ReportStatus.GENERATED) {

            downloadUrl =
                    "/api/reports/"
                            + report.getId()
                            + "/download";
        }

        return ExecutionReportResponse.builder()

                .id(report.getId())

                .executionId(report.getExecutionId())

                .executionRevision(
                        report.getExecutionRevision()
                )

                .reportName(report.getReportName())

                .reportType(report.getReportType())

                .generationType(report.getGenerationType())

                .status(report.getStatus())

                .version(report.getVersion())

                .fileSize(report.getFileSize())

                .requestedBy(report.getRequestedBy())

                .requestedAt(report.getRequestedAt())

                .generatedAt(report.getGeneratedAt())

                .errorMessage(
                        report.getStatus() == ReportStatus.FAILED
                                ? "Report generation failed"
                                : null
                )

                .retryCount(report.getRetryCount())

                .updatedAt(report.getUpdatedAt())

                .downloadUrl(downloadUrl)

                .build();
    }

    public ApiResponse<ExecutionReportResponse> generateReport(
            Long executionId,
            GenerateReportRequest request) {

        TestExecutionResponse execution =
                executionDataService.getExecutionMetadata(
                        executionId
                );

        executionDataService.validateReportEligibility(
                execution
        );

        ExecutionReport report =
                registerReportWithRetry(
                        execution,
                        request.getReportType(),
                        ReportGenerationType.MANUAL,
                        request.getRequestedBy(),
                        null
                );

        ExecutionReportResponse response =
                buildReportResponse(report);

        if (report.getStatus() == ReportStatus.GENERATED) {

            return new ApiResponse<>(
                    HttpStatus.OK.value(),
                    "Existing report retrieved successfully",
                    response
            );
        }

        return new ApiResponse<>(
                HttpStatus.ACCEPTED.value(),
                "Report generation request accepted",
                response
        );
    }

    private ExecutionReport registerReportWithRetry(
            TestExecutionResponse execution,
            ReportType reportType,
            ReportGenerationType generationType,
            Long requestedBy,
            String sourceEventId) {

        for (int attempt = 1;
             attempt <= MAX_REGISTRATION_ATTEMPTS;
             attempt++) {

            try {

                return reportRegistrationService
                        .registerOrReuseReport(
                                execution,
                                reportType,
                                generationType,
                                requestedBy,
                                sourceEventId
                        );

            } catch (DataIntegrityViolationException
                     | PessimisticLockingFailureException exception) {

                log.warn(
                        "Report registration attempt {} failed. "
                                + "Execution ID: {}, Report type: {}, "
                                + "Revision: {}",
                        attempt,
                        execution.getId(),
                        reportType,
                        execution.getExecutionRevision()
                );

                if (attempt == MAX_REGISTRATION_ATTEMPTS) {

                    throw new ReportRegistrationConflictException(
                            "Unable to register execution report",
                            exception
                    );
                }
            }
        }

        throw new IllegalStateException(
                "Unexpected report registration state"
        );
    }

    public ApiResponse<ExecutionReportResponse> getReportById(
            Long reportId) {

        ExecutionReport report = executionReportRepository
                .findById(reportId)
                .orElseThrow(() ->
                        new ReportNotFoundException(
                                "Report not found with ID: "
                                        + reportId
                        )
                );

        return new ApiResponse<>(
                HttpStatus.OK.value(),
                "Report details retrieved successfully",
                buildReportResponse(report)
        );
    }

    public ApiResponse<List<ExecutionReportResponse>> getReportsByExecutionId(Long executionId) {

        executionDataService.getExecutionMetadata(executionId);

        List<ExecutionReportResponse> reports =
                executionReportRepository
                        .findAllByExecutionIdOrderByRequestedAtDesc(
                                executionId
                        )
                        .stream()
                        .map(this::buildReportResponse)
                        .toList();

        return new ApiResponse<>(
                HttpStatus.OK.value(),
                "Execution reports retrieved successfully",
                reports
        );
    }
}