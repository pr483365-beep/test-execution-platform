package com.ramya.shop.reportingservice.service.storage;

import com.ramya.shop.reportingservice.config.S3Properties;
import com.ramya.shop.reportingservice.exception.ReportStorageException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class S3StorageServiceTest {

    @Mock
    private S3Client s3Client;

    private S3Properties s3Properties;

    private S3StorageService s3StorageService;

    private static final String BUCKET_NAME =
            "test-execution-reports";

    private static final String OBJECT_KEY =
            "executions/101/detailed/report-v1.pdf";

    private static final byte[] PDF_BYTES =
            {37, 80, 68, 70, 45, 49, 46, 52};

    @BeforeEach
    void setUp() {

        s3Properties = new S3Properties();
        s3Properties.setBucketName(BUCKET_NAME);

        s3StorageService = new S3StorageService(
                s3Client,
                s3Properties
        );
    }

    @Test
    void shouldUploadReportSuccessfully() {

        PutObjectResponse response =
                PutObjectResponse.builder()
                        .eTag("sample-etag")
                        .build();

        when(s3Client.putObject(
                any(PutObjectRequest.class),
                any(RequestBody.class)
        )).thenReturn(response);

        s3StorageService.uploadReport(
                OBJECT_KEY,
                PDF_BYTES
        );

        ArgumentCaptor<PutObjectRequest> requestCaptor =
                ArgumentCaptor.forClass(PutObjectRequest.class);

        verify(s3Client, times(1)).putObject(
                requestCaptor.capture(),
                any(RequestBody.class)
        );

        PutObjectRequest request =
                requestCaptor.getValue();

        assertEquals(BUCKET_NAME, request.bucket());
        assertEquals(OBJECT_KEY, request.key());
        assertEquals("application/pdf", request.contentType());
        assertEquals((long) PDF_BYTES.length,
                request.contentLength());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void shouldRejectUploadWithInvalidObjectKey(
            String objectKey) {

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> s3StorageService.uploadReport(
                        objectKey, PDF_BYTES
                )
        );

        assertEquals(
                "Object key must not be blank",
                exception.getMessage()
        );

        verifyNoInteractions(s3Client);
    }

    @Test
    void shouldRejectUploadWithNullPdfContent() {

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> s3StorageService.uploadReport(
                        OBJECT_KEY, null
                )
        );

        assertEquals(
                "PDF content must not be empty",
                exception.getMessage()
        );

        verifyNoInteractions(s3Client);
    }

    @Test
    void shouldRejectUploadWithEmptyPdfContent() {

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> s3StorageService.uploadReport(
                        OBJECT_KEY, new byte[0]
                )
        );

        assertEquals(
                "PDF content must not be empty",
                exception.getMessage()
        );

        verifyNoInteractions(s3Client);
    }

    @Test
    void shouldThrowExceptionWhenUploadFails() {

        SdkClientException sdkException =
                SdkClientException.builder()
                        .message("Connection refused")
                        .build();

        when(s3Client.putObject(
                any(PutObjectRequest.class),
                any(RequestBody.class)
        )).thenThrow(sdkException);

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> s3StorageService.uploadReport(
                        OBJECT_KEY, PDF_BYTES
                )
        );

        assertEquals(
                "Unable to upload report to storage",
                exception.getMessage()
        );

        assertSame(sdkException, exception.getCause());
    }

    @Test
    void shouldDownloadReportSuccessfully() {

        GetObjectResponse response =
                GetObjectResponse.builder()
                        .contentType("application/pdf")
                        .contentLength((long) PDF_BYTES.length)
                        .build();

        ResponseBytes<GetObjectResponse> responseBytes =
                ResponseBytes.fromByteArray(
                        response, PDF_BYTES
                );

        when(s3Client.getObjectAsBytes(
                any(GetObjectRequest.class)
        )).thenReturn(responseBytes);

        byte[] downloadedPdf =
                s3StorageService.downloadReport(OBJECT_KEY);

        assertArrayEquals(PDF_BYTES, downloadedPdf);

        ArgumentCaptor<GetObjectRequest> requestCaptor =
                ArgumentCaptor.forClass(GetObjectRequest.class);

        verify(s3Client).getObjectAsBytes(
                requestCaptor.capture()
        );

        GetObjectRequest request =
                requestCaptor.getValue();

        assertEquals(BUCKET_NAME, request.bucket());
        assertEquals(OBJECT_KEY, request.key());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void shouldRejectDownloadWithInvalidObjectKey(
            String objectKey) {

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> s3StorageService.downloadReport(objectKey)
        );

        assertEquals(
                "Object key must not be blank",
                exception.getMessage()
        );

        verifyNoInteractions(s3Client);
    }

    @Test
    void shouldThrowExceptionWhenDownloadObjectIsMissing() {

        NoSuchKeyException sdkException =
                NoSuchKeyException.builder()
                        .message("Object not found")
                        .statusCode(404)
                        .build();

        when(s3Client.getObjectAsBytes(
                any(GetObjectRequest.class)
        )).thenThrow(sdkException);

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> s3StorageService.downloadReport(OBJECT_KEY)
        );

        assertEquals(
                "Unable to download report from storage",
                exception.getMessage()
        );

        assertSame(sdkException, exception.getCause());
    }

    @Test
    void shouldThrowExceptionWhenDownloadConnectionFails() {

        SdkClientException sdkException =
                SdkClientException.builder()
                        .message("Connection timed out")
                        .build();

        when(s3Client.getObjectAsBytes(
                any(GetObjectRequest.class)
        )).thenThrow(sdkException);

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> s3StorageService.downloadReport(OBJECT_KEY)
        );

        assertEquals(
                "Unable to download report from storage",
                exception.getMessage()
        );

        assertSame(sdkException, exception.getCause());
    }

    @Test
    void shouldReturnTrueWhenReportExists() {

        when(s3Client.headObject(
                any(HeadObjectRequest.class)
        )).thenReturn(
                HeadObjectResponse.builder().build()
        );

        assertTrue(
                s3StorageService.doesReportExist(OBJECT_KEY)
        );

        ArgumentCaptor<HeadObjectRequest> requestCaptor =
                ArgumentCaptor.forClass(HeadObjectRequest.class);

        verify(s3Client).headObject(
                requestCaptor.capture()
        );

        HeadObjectRequest request =
                requestCaptor.getValue();

        assertEquals(BUCKET_NAME, request.bucket());
        assertEquals(OBJECT_KEY, request.key());
    }

    @Test
    void shouldReturnFalseWhenReportDoesNotExist() {

        S3Exception sdkException = mock(S3Exception.class);

        when(sdkException.statusCode()).thenReturn(404);

        when(s3Client.headObject(
                any(HeadObjectRequest.class)
        )).thenThrow(sdkException);

        assertFalse(
                s3StorageService.doesReportExist(OBJECT_KEY)
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 403, 429, 500, 503})
    void shouldThrowExceptionForStorageServiceErrors(
            int statusCode) {

        S3Exception sdkException = mock(S3Exception.class);

        when(sdkException.statusCode()).thenReturn(statusCode);

        when(s3Client.headObject(
                any(HeadObjectRequest.class)
        )).thenThrow(sdkException);

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> s3StorageService.doesReportExist(OBJECT_KEY)
        );

        assertEquals(
                "Unable to verify report existence in storage",
                exception.getMessage()
        );

        assertSame(sdkException, exception.getCause());
    }

    @Test
    void shouldThrowExceptionWhenStorageIsUnreachable() {

        SdkClientException sdkException =
                SdkClientException.builder()
                        .message("Connection refused")
                        .build();

        when(s3Client.headObject(
                any(HeadObjectRequest.class)
        )).thenThrow(sdkException);

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> s3StorageService.doesReportExist(OBJECT_KEY)
        );

        assertEquals(
                "Unable to communicate with report storage",
                exception.getMessage()
        );

        assertSame(sdkException, exception.getCause());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void shouldRejectExistenceCheckWithInvalidObjectKey(
            String objectKey) {

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> s3StorageService.doesReportExist(objectKey)
        );

        assertEquals(
                "Object key must not be blank",
                exception.getMessage()
        );

        verifyNoInteractions(s3Client);
    }

    @Test
    void shouldOpenReportStreamSuccessfully() {

        GetObjectResponse response =
                GetObjectResponse.builder()
                        .contentType("application/pdf")
                        .contentLength((long) PDF_BYTES.length)
                        .build();

        ResponseInputStream<GetObjectResponse> inputStream =
                new ResponseInputStream<>(
                        response,
                        new java.io.ByteArrayInputStream(PDF_BYTES)
                );

        when(s3Client.getObject(
                any(GetObjectRequest.class)
        )).thenReturn(inputStream);

        try (ResponseInputStream<GetObjectResponse> result =
                     s3StorageService.openReportStream(OBJECT_KEY)) {

            assertSame(inputStream, result);

            assertEquals(
                    (long) PDF_BYTES.length,
                    result.response().contentLength()
            );

            assertArrayEquals(PDF_BYTES, result.readAllBytes());

        } catch (java.io.IOException exception) {

            fail("Unable to read report stream", exception);
        }

        ArgumentCaptor<GetObjectRequest> requestCaptor =
                ArgumentCaptor.forClass(GetObjectRequest.class);

        verify(s3Client).getObject(requestCaptor.capture());

        GetObjectRequest request = requestCaptor.getValue();

        assertEquals(BUCKET_NAME, request.bucket());
        assertEquals(OBJECT_KEY, request.key());

        verify(s3Client, never()).getObjectAsBytes(
                any(GetObjectRequest.class)
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void shouldRejectStreamWithInvalidObjectKey(
            String objectKey) {

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> s3StorageService.openReportStream(objectKey)
        );

        assertEquals(
                "Object key must not be blank",
                exception.getMessage()
        );

        verifyNoInteractions(s3Client);
    }

    @Test
    void shouldThrowExceptionWhenStreamObjectIsMissing() {

        NoSuchKeyException sdkException =
                NoSuchKeyException.builder()
                        .message("Object not found")
                        .statusCode(404)
                        .build();

        when(s3Client.getObject(
                any(GetObjectRequest.class)
        )).thenThrow(sdkException);

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> s3StorageService.openReportStream(OBJECT_KEY)
        );

        assertEquals(
                "Unable to open report stream from storage",
                exception.getMessage()
        );

        assertSame(sdkException, exception.getCause());
    }

    @Test
    void shouldThrowExceptionWhenOpeningStreamFails() {

        SdkClientException sdkException =
                SdkClientException.builder()
                        .message("Connection refused")
                        .cause(new java.net.ConnectException(
                                "Connection refused"
                        ))
                        .build();

        when(s3Client.getObject(
                any(GetObjectRequest.class)
        )).thenThrow(sdkException);

        ReportStorageException exception = assertThrows(
                ReportStorageException.class,
                () -> s3StorageService.openReportStream(OBJECT_KEY)
        );

        assertEquals(
                "Unable to open report stream from storage",
                exception.getMessage()
        );

        assertSame(sdkException, exception.getCause());
    }


}