package com.ramya.shop.reportingservice.controller;

import com.ramya.shop.reportingservice.dto.ApiResponse;
import com.ramya.shop.reportingservice.dto.ExecutionReportResponse;
import com.ramya.shop.reportingservice.dto.GenerateReportRequest;
import com.ramya.shop.reportingservice.service.ReportService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.ramya.shop.reportingservice.dto.ReportDownloadMetadata;
import com.ramya.shop.reportingservice.service.ReportDownloadService;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.nio.charset.StandardCharsets;

import java.util.List;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    private final ReportDownloadService reportDownloadService;

    @PostMapping("/executions/{executionId}")
    public ResponseEntity<ApiResponse<ExecutionReportResponse>>
    generateReport(
            @PathVariable Long executionId,
            @Valid @RequestBody GenerateReportRequest request) {

        ApiResponse<ExecutionReportResponse> response =
                reportService.generateReport(
                        executionId, request
                );

        return ResponseEntity
                .status(response.getStatus())
                .body(response);
    }

    @GetMapping("/{reportId}")
    public ResponseEntity<ApiResponse<ExecutionReportResponse>>
    getReportById(
            @PathVariable Long reportId) {

        ApiResponse<ExecutionReportResponse> response =
                reportService.getReportById(reportId);

        return ResponseEntity
                .status(response.getStatus())
                .body(response);
    }

    @GetMapping("/executions/{executionId}")
    public ResponseEntity<ApiResponse<List<ExecutionReportResponse>>>
    getReportsByExecutionId(
            @PathVariable Long executionId) {

        ApiResponse<List<ExecutionReportResponse>> response =
                reportService.getReportsByExecutionId(executionId);

        return ResponseEntity
                .status(response.getStatus())
                .body(response);
    }

    @GetMapping("/{reportId}/download")
    public ResponseEntity<StreamingResponseBody> downloadReport(
            @PathVariable Long reportId) {

        ReportDownloadMetadata metadata =
                reportDownloadService.getDownloadMetadata(reportId);

        StreamingResponseBody responseBody = outputStream ->
                reportDownloadService.streamReport(
                        metadata,
                        outputStream
                );

        ContentDisposition contentDisposition =
                ContentDisposition.attachment()
                        .filename(
                                metadata.fileName(),
                                StandardCharsets.UTF_8
                        )
                        .build();

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(metadata.fileSize())
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        contentDisposition.toString()
                )
                .header(
                        "X-Content-Type-Options",
                        "nosniff"
                )
                .cacheControl(CacheControl.noStore())
                .body(responseBody);
    }
}