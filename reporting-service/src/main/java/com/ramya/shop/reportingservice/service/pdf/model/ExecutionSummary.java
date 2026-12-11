package com.ramya.shop.reportingservice.service.pdf.model;

public record ExecutionSummary(
        int totalTestCases,
        int passedCount,
        int failedCount,
        int blockedCount,
        int notRunCount,
        double passPercentage
) {
}