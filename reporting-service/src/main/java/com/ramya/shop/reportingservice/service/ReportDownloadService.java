package com.ramya.shop.reportingservice.service;

import com.ramya.shop.reportingservice.dto.ReportDownloadMetadata;
import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportStatus;
import com.ramya.shop.reportingservice.exception.ReportNotFoundException;
import com.ramya.shop.reportingservice.exception.ReportNotReadyException;
import com.ramya.shop.reportingservice.exception.ReportStorageException;
import com.ramya.shop.reportingservice.repository.ExecutionReportRepository;
import com.ramya.shop.reportingservice.service.storage.S3StorageService;
import com.ramya.shop.reportingservice.exception.ServiceUnavailableException;
import com.ramya.shop.reportingservice.retry.ReportFailureClassifier;
import com.ramya.shop.reportingservice.enums.ReportFailureType;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;

import java.io.IOException;
import java.io.OutputStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportDownloadService {

    private final ExecutionReportRepository executionReportRepository;

    private final S3StorageService s3StorageService;
    private final ReportFailureClassifier reportFailureClassifier;

    @Transactional(readOnly = true)
    public ReportDownloadMetadata getDownloadMetadata(Long reportId) {

        ExecutionReport report = executionReportRepository
                .findById(reportId)
                .orElseThrow(() ->
                        new ReportNotFoundException(
                                "Report not found with ID: " + reportId
                        )
                );

        validateReportForDownload(report);

        return new ReportDownloadMetadata(
                report.getId(),
                report.getReportName(),
                report.getS3ObjectKey(),
                report.getFileSize()
        );
    }

    private void validateReportForDownload(ExecutionReport report) {

        if (report.getStatus() != ReportStatus.GENERATED) {

            throw new ReportNotReadyException(
                    "Report is not available for download. "
                            + "Current status: " + report.getStatus()
            );
        }

        if (!StringUtils.hasText(report.getReportName())
                || !StringUtils.hasText(report.getS3ObjectKey())
                || report.getFileSize() == null
                || report.getFileSize() <= 0) {

            log.error(
                    "Invalid download metadata for report ID: {}",
                    report.getId()
            );

            throw new ReportStorageException(
                    "Generated report contains invalid storage metadata"
            );
        }
    }

    public void streamReport(
            ReportDownloadMetadata metadata,
            OutputStream outputStream
    ) throws IOException {

        try (ResponseInputStream<GetObjectResponse> inputStream =
                     s3StorageService.openReportStream(
                             metadata.objectKey()
                     )) {

            try {

                Long storageFileSize =
                        inputStream.response().contentLength();

                if (!metadata.fileSize().equals(storageFileSize)) {

                    throw new ReportStorageException(
                            "Stored report file size does not match metadata"
                    );
                }

                long transferredBytes =
                        inputStream.transferTo(outputStream);

                if (transferredBytes != metadata.fileSize()) {

                    throw new IOException(
                            "Incomplete report file transfer"
                    );
                }

                outputStream.flush();

                log.info(
                        "Report streamed successfully. "
                                + "Report ID: {}, Bytes transferred: {}",
                        metadata.reportId(),
                        transferredBytes
                );

            } catch (IOException | RuntimeException exception) {

                inputStream.abort();

                throw exception;
            }

        } catch (ReportStorageException exception) {

            log.error(
                    "Report storage operation failed. Report ID: {}",
                    metadata.reportId(),
                    exception
            );

            throw classifyStorageFailure(exception);

        } catch (IOException | RuntimeException exception) {

            log.error(
                    "Report streaming failed. Report ID: {}",
                    metadata.reportId(),
                    exception
            );

            throw exception;
        }
    }

    private RuntimeException classifyStorageFailure(
            ReportStorageException exception
    ) {

        ReportFailureType failureType =
                reportFailureClassifier.classify(exception);

        if (failureType == ReportFailureType.TRANSIENT) {

            return new ServiceUnavailableException(
                    "Report storage is temporarily unavailable",
                    exception
            );
        }

        return exception;
    }
}