package com.ramya.shop.notificationservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "reporting-service",
        url = "${services.reporting-service.url}"
)
public interface ReportingServiceClient {

    @GetMapping(
            value = "/api/reports/{reportId}/download",
            produces = "application/pdf"
    )
    ResponseEntity<byte[]> downloadReport(
            @PathVariable("reportId") Long reportId
    );
}