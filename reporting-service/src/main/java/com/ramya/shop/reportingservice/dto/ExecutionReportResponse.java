package com.ramya.shop.reportingservice.dto;

import com.ramya.shop.reportingservice.enums.ReportType;
import com.ramya.shop.reportingservice.enums.ReportGenerationType;
import com.ramya.shop.reportingservice.enums.ReportStatus;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class ExecutionReportResponse {

    private Long id;

    private Long executionId;

    private Long executionRevision;

    private String reportName;

    private ReportType reportType;

    private ReportGenerationType generationType;

    private ReportStatus status;

    private Integer version;

    private Long fileSize;

    private Long requestedBy;

    private LocalDateTime requestedAt;

    private LocalDateTime generatedAt;

    private String errorMessage;

    private Integer retryCount;

    private LocalDateTime updatedAt;

    private String downloadUrl;
}