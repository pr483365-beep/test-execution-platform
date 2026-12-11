package com.ramya.shop.notificationservice.event;

public record ReportGeneratedEvent(

        String eventId,

        Long reportId,

        Long executionId,

        Long executionRevision,

        String reportName,

        String reportType,

        String generationType,

        Long requestedBy,

        Long fileSize,

        String generatedAt

) {
}