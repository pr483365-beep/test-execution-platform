package com.ramya.shop.reportingservice.service;

import com.ramya.shop.reportingservice.dto.ReportDownloadMetadata;
import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportStatus;
import com.ramya.shop.reportingservice.enums.ReportFailureType;
import com.ramya.shop.reportingservice.exception.*;
import com.ramya.shop.reportingservice.repository.ExecutionReportRepository;
import com.ramya.shop.reportingservice.retry.ReportFailureClassifier;
import com.ramya.shop.reportingservice.service.storage.S3StorageService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportDownloadServiceTest {

    @Mock
    private ExecutionReportRepository executionReportRepository;

    @Mock
    private S3StorageService s3StorageService;

    @Mock
    private ReportFailureClassifier reportFailureClassifier;

    @InjectMocks
    private ReportDownloadService reportDownloadService;

    private static final Long REPORT_ID = 101L;

    private static final String FILE_NAME =
            "Regression_Execution_v1.pdf";

    private static final String OBJECT_KEY =
            "executions/201/detailed/report-v1/test.pdf";

    private static final byte[] PDF_BYTES =
            {37, 80, 68, 70, 45, 49, 46, 52};

    private static final Long FILE_SIZE =
            (long) PDF_BYTES.length;

    // Helper methods

    private ExecutionReport createGeneratedReport() {

        ExecutionReport report = new ExecutionReport();

        report.setId(REPORT_ID);
        report.setStatus(ReportStatus.GENERATED);
        report.setReportName(FILE_NAME);
        report.setS3ObjectKey(OBJECT_KEY);
        report.setFileSize(FILE_SIZE);

        return report;
    }

    private ReportDownloadMetadata createMetadata() {

        return new ReportDownloadMetadata(
                REPORT_ID,
                FILE_NAME,
                OBJECT_KEY,
                FILE_SIZE
        );
    }

    private void mockExistingReport(ExecutionReport report) {

        when(executionReportRepository.findById(REPORT_ID))
                .thenReturn(Optional.of(report));
    }

    private ResponseInputStream<GetObjectResponse>
    mockReportStream(byte[] content, Long contentLength) {

        GetObjectResponse response =
                GetObjectResponse.builder()
                        .contentType("application/pdf")
                        .contentLength(contentLength)
                        .build();

        ResponseInputStream<GetObjectResponse> inputStream =
                spy(new ResponseInputStream<>(
                        response,
                        new ByteArrayInputStream(content)
                ));

        when(s3StorageService.openReportStream(OBJECT_KEY))
                .thenReturn(inputStream);

        return inputStream;
    }

    // Metadata tests

    @Test
    void shouldRetrieveDownloadMetadataSuccessfully() {

        ExecutionReport report = createGeneratedReport();

        mockExistingReport(report);

        ReportDownloadMetadata metadata =
                reportDownloadService.getDownloadMetadata(
                        REPORT_ID
                );

        assertEquals(REPORT_ID, metadata.reportId());
        assertEquals(FILE_NAME, metadata.fileName());
        assertEquals(OBJECT_KEY, metadata.objectKey());
        assertEquals(FILE_SIZE, metadata.fileSize());

        verify(executionReportRepository).findById(REPORT_ID);

        verifyNoMoreInteractions(executionReportRepository);

        verifyNoInteractions(
                s3StorageService,
                reportFailureClassifier
        );
    }

    @Test
    void shouldThrowExceptionWhenReportDoesNotExist() {

        when(executionReportRepository.findById(REPORT_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                ReportNotFoundException.class,
                () -> reportDownloadService
                        .getDownloadMetadata(REPORT_ID)
        );

        verifyNoInteractions(s3StorageService);
    }

    @ParameterizedTest
    @EnumSource(
            value = ReportStatus.class,
            names = {"PENDING", "GENERATING", "FAILED"}
    )
    void shouldRejectReportThatIsNotGenerated(
            ReportStatus status) {

        ExecutionReport report = createGeneratedReport();

        report.setStatus(status);

        mockExistingReport(report);

        ReportNotReadyException exception = assertThrows(
                ReportNotReadyException.class,
                () -> reportDownloadService
                        .getDownloadMetadata(REPORT_ID)
        );

        assertTrue(
                exception.getMessage().contains(status.name())
        );

        verifyNoInteractions(s3StorageService);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void shouldRejectInvalidReportName(String reportName) {

        ExecutionReport report = createGeneratedReport();

        report.setReportName(reportName);

        mockExistingReport(report);

        assertThrows(
                ReportStorageException.class,
                () -> reportDownloadService
                        .getDownloadMetadata(REPORT_ID)
        );

        verifyNoInteractions(s3StorageService);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void shouldRejectInvalidObjectKey(String objectKey) {

        ExecutionReport report = createGeneratedReport();

        report.setS3ObjectKey(objectKey);

        mockExistingReport(report);

        assertThrows(
                ReportStorageException.class,
                () -> reportDownloadService
                        .getDownloadMetadata(REPORT_ID)
        );

        verifyNoInteractions(s3StorageService);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -1L, -100L})
    void shouldRejectInvalidFileSize(Long fileSize) {

        ExecutionReport report = createGeneratedReport();

        report.setFileSize(fileSize);

        mockExistingReport(report);

        assertThrows(
                ReportStorageException.class,
                () -> reportDownloadService
                        .getDownloadMetadata(REPORT_ID)
        );

        verifyNoInteractions(s3StorageService);
    }

    // Streaming tests

    @Test
    void shouldStreamReportSuccessfully() throws IOException {

        ResponseInputStream<GetObjectResponse> inputStream =
                mockReportStream(PDF_BYTES, FILE_SIZE);

        ByteArrayOutputStream outputStream =
                spy(new ByteArrayOutputStream());

        reportDownloadService.streamReport(
                createMetadata(),
                outputStream
        );

        assertArrayEquals(
                PDF_BYTES,
                outputStream.toByteArray()
        );

        verify(s3StorageService).openReportStream(OBJECT_KEY);

        verify(inputStream).close();

        verify(inputStream, never()).abort();

        verify(outputStream).flush();

        verify(outputStream, never()).close();

        verifyNoInteractions(
                executionReportRepository,
                reportFailureClassifier
        );
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, 1L, 100L})
    void shouldRejectStorageFileSizeMismatch(
            Long storageFileSize) throws IOException {

        ResponseInputStream<GetObjectResponse> inputStream =
                mockReportStream(PDF_BYTES, storageFileSize);

        ByteArrayOutputStream outputStream =
                new ByteArrayOutputStream();

        when(reportFailureClassifier.classify(
                any(ReportStorageException.class)
        )).thenReturn(ReportFailureType.UNKNOWN);

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> reportDownloadService.streamReport(
                        createMetadata(),
                        outputStream
                )
        );

        assertEquals(
                "Stored report file size does not match metadata",
                exception.getMessage()
        );

        assertEquals(0, outputStream.size());

        verify(inputStream).abort();
        verify(inputStream).close();

        verifyNoInteractions(executionReportRepository);
    }

    @Test
    void shouldDetectIncompleteFileTransfer()
            throws IOException {

        byte[] incompletePdf = {37, 80, 68};

        ResponseInputStream<GetObjectResponse> inputStream =
                mockReportStream(incompletePdf, FILE_SIZE);

        ByteArrayOutputStream outputStream =
                new ByteArrayOutputStream();

        IOException exception = assertThrows(
                IOException.class,
                () -> reportDownloadService.streamReport(
                        createMetadata(),
                        outputStream
                )
        );

        assertEquals(
                "Incomplete report file transfer",
                exception.getMessage()
        );

        verify(inputStream).abort();
        verify(inputStream).close();

        verifyNoInteractions(executionReportRepository);
    }

    @Test
    void shouldAbortStreamWhenOutputWriteFails()
            throws IOException {

        ResponseInputStream<GetObjectResponse> inputStream =
                mockReportStream(PDF_BYTES, FILE_SIZE);

        OutputStream outputStream = mock(OutputStream.class);

        IOException writeException =
                new IOException("Client connection closed");

        doThrow(writeException)
                .when(outputStream)
                .write(any(byte[].class), anyInt(), anyInt());

        IOException exception = assertThrows(
                IOException.class,
                () -> reportDownloadService.streamReport(
                        createMetadata(),
                        outputStream
                )
        );

        assertSame(writeException, exception);

        verify(inputStream).abort();
        verify(inputStream).close();

        verify(outputStream, never()).close();

        verifyNoInteractions(executionReportRepository);
    }

    @Test
    void shouldAbortStreamWhenOutputFlushFails()
            throws IOException {

        ResponseInputStream<GetObjectResponse> inputStream =
                mockReportStream(PDF_BYTES, FILE_SIZE);

        OutputStream outputStream = mock(OutputStream.class);

        IOException flushException =
                new IOException("Unable to flush response");

        doThrow(flushException)
                .when(outputStream).flush();

        IOException exception = assertThrows(
                IOException.class,
                () -> reportDownloadService.streamReport(
                        createMetadata(),
                        outputStream
                )
        );

        assertSame(flushException, exception);

        verify(inputStream).abort();
        verify(inputStream).close();

        verify(outputStream, never()).close();
    }

    // Storage failure classification tests

    @Test
    void shouldConvertTransientStorageFailureToServiceUnavailable() {

        ReportStorageException storageException =
                new ReportStorageException(
                        "Temporary storage failure"
                );

        when(s3StorageService.openReportStream(OBJECT_KEY))
                .thenThrow(storageException);

        when(reportFailureClassifier.classify(storageException))
                .thenReturn(ReportFailureType.TRANSIENT);

        ByteArrayOutputStream outputStream =
                new ByteArrayOutputStream();

        ServiceUnavailableException exception = assertThrows(
                ServiceUnavailableException.class,
                () -> reportDownloadService.streamReport(
                        createMetadata(),
                        outputStream
                )
        );

        assertSame(storageException, exception.getCause());

        assertEquals(0, outputStream.size());

        verifyNoInteractions(executionReportRepository);
    }

    @ParameterizedTest
    @EnumSource(
            value = ReportFailureType.class,
            names = {"PERMANENT", "UNKNOWN"}
    )
    void shouldPreserveNonTransientStorageFailure(
            ReportFailureType failureType) {

        ReportStorageException storageException =
                new ReportStorageException(
                        "Unable to retrieve stored report"
                );

        when(s3StorageService.openReportStream(OBJECT_KEY))
                .thenThrow(storageException);

        when(reportFailureClassifier.classify(storageException))
                .thenReturn(failureType);

        ByteArrayOutputStream outputStream =
                new ByteArrayOutputStream();

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> reportDownloadService.streamReport(
                        createMetadata(),
                        outputStream
                )
        );

        assertSame(storageException, exception);

        assertEquals(0, outputStream.size());

        verifyNoInteractions(executionReportRepository);
    }
}