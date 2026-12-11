package com.ramya.shop.reportingservice.service.storage;

import com.ramya.shop.reportingservice.config.S3Properties;
import com.ramya.shop.reportingservice.service.pdf.PdfGenerationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("local")
class S3StorageServiceIT {

    @Autowired
    private S3StorageService s3StorageService;

    @Autowired
    private PdfGenerationService pdfGenerationService;

    @Autowired
    private S3Client s3Client;

    @Autowired
    private S3Properties s3Properties;

    @Test
    void shouldUploadSamplePdfToMinio() {

        // Arrange
        byte[] pdfBytes =
                pdfGenerationService.generateSamplePdf();

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 0);

        String objectKey =
                "integration-tests/sample-report.pdf";

        // Act
        s3StorageService.uploadReport(objectKey, pdfBytes);

        // Assert
        HeadObjectRequest request = HeadObjectRequest.builder()
                .bucket(s3Properties.getBucketName())
                .key(objectKey)
                .build();

        HeadObjectResponse response =
                s3Client.headObject(request);

        assertEquals(
                (long) pdfBytes.length,
                response.contentLength()
        );

        assertEquals(
                "application/pdf",
                response.contentType()
        );

        assertNotNull(response.eTag());
    }

    @Test
    void shouldDownloadUploadedPdfFromMinio() {

        // Arrange
        byte[] originalPdf =
                pdfGenerationService.generateSamplePdf();

        assertNotNull(originalPdf);
        assertTrue(originalPdf.length > 0);

        String objectKey =
                "integration-tests/download-test-"
                        + UUID.randomUUID() + ".pdf";

        s3StorageService.uploadReport(objectKey, originalPdf);

        // Act
        byte[] downloadedPdf =
                s3StorageService.downloadReport(objectKey);

        // Assert
        assertNotNull(downloadedPdf);

        assertEquals(
                originalPdf.length,
                downloadedPdf.length
        );

        assertArrayEquals(
                originalPdf,
                downloadedPdf
        );
    }

    @Test
    void shouldReturnTrueWhenReportExists() {

        // Arrange
        byte[] pdfBytes =
                pdfGenerationService.generateSamplePdf();

        String objectKey =
                "integration-tests/existing-report-"
                        + UUID.randomUUID() + ".pdf";

        s3StorageService.uploadReport(objectKey, pdfBytes);

        // Act
        boolean exists =
                s3StorageService.doesReportExist(objectKey);

        // Assert
        assertTrue(exists);
    }

    @Test
    void shouldReturnFalseWhenReportDoesNotExist() {

        // Arrange
        String objectKey =
                "integration-tests/nonexistent-report-"
                        + UUID.randomUUID() + ".pdf";

        // Act
        boolean exists =
                s3StorageService.doesReportExist(objectKey);

        // Assert
        assertFalse(exists);
    }
}