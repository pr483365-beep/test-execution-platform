package com.ramya.shop.reportingservice.dto;

import com.ramya.shop.reportingservice.enums.ReportType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class GenerateReportRequest {

    @NotNull(message = "Report type is required")
    private ReportType reportType;

    @NotNull(message = "Requested by user ID is required")
    @Positive(message = "User ID must be positive")
    private Long requestedBy;
}