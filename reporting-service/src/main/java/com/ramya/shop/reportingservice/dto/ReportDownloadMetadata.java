package com.ramya.shop.reportingservice.dto;

public record ReportDownloadMetadata(
        Long reportId,
        String fileName,
        String objectKey,
        Long fileSize
) {
}