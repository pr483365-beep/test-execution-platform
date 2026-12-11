package com.ramya.shop.reportingservice.service.storage;

import com.ramya.shop.reportingservice.config.S3Properties;
import com.ramya.shop.reportingservice.exception.ReportStorageException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Service
@RequiredArgsConstructor
@Slf4j
public class S3StorageService {

    private final S3Client s3Client;

    private final S3Properties s3Properties;

    public void uploadReport(String objectKey, byte[] pdfBytes) {

        validateUploadRequest(objectKey, pdfBytes);

        try {

            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(s3Properties.getBucketName())
                    .key(objectKey)
                    .contentType("application/pdf")
                    .contentLength((long) pdfBytes.length)
                    .build();

            PutObjectResponse response = s3Client.putObject(
                    request,
                    RequestBody.fromBytes(pdfBytes)
            );

            log.info(
                    "Report uploaded successfully. Bucket: {}, "
                            + "Object key: {}, File size: {} bytes, ETag: {}",
                    s3Properties.getBucketName(),
                    objectKey,
                    pdfBytes.length,
                    response.eTag()
            );

        } catch (SdkException exception) {

            log.error(
                    "Failed to upload report. Bucket: {}, Object key: {}",
                    s3Properties.getBucketName(),
                    objectKey,
                    exception
            );

            throw new ReportStorageException(
                    "Unable to upload report to storage",
                    exception
            );
        }
    }

    private void validateUploadRequest(
            String objectKey, byte[] pdfBytes) {

        validateObjectKey(objectKey);

        if (pdfBytes == null || pdfBytes.length == 0) {

            throw new ReportStorageException(
                    "PDF content must not be empty"
            );
        }
    }

    public byte[] downloadReport(String objectKey) {

        validateObjectKey(objectKey);

        try {

            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(s3Properties.getBucketName())
                    .key(objectKey)
                    .build();

            ResponseBytes<GetObjectResponse> response =
                    s3Client.getObjectAsBytes(request);

            byte[] pdfBytes = response.asByteArray();

            log.info(
                    "Report downloaded successfully. Bucket: {}, "
                            + "Object key: {}, File size: {} bytes",
                    s3Properties.getBucketName(),
                    objectKey,
                    pdfBytes.length
            );

            return pdfBytes;

        } catch (SdkException exception) {

            log.error(
                    "Failed to download report. Bucket: {}, Object key: {}",
                    s3Properties.getBucketName(),
                    objectKey,
                    exception
            );

            throw new ReportStorageException(
                    "Unable to download report from storage",
                    exception
            );
        }
    }

    private void validateObjectKey(String objectKey) {

        if (!StringUtils.hasText(objectKey)) {

            throw new ReportStorageException(
                    "Object key must not be blank"
            );
        }
    }

    public boolean doesReportExist(String objectKey) {

        validateObjectKey(objectKey);

        try {

            HeadObjectRequest request = HeadObjectRequest.builder()
                    .bucket(s3Properties.getBucketName())
                    .key(objectKey)
                    .build();

            s3Client.headObject(request);

            return true;

        } catch (S3Exception exception) {

            if (exception.statusCode() == 404) {

                log.warn(
                        "Report object not found. Bucket: {}, Object key: {}",
                        s3Properties.getBucketName(),
                        objectKey
                );

                return false;
            }

            log.error(
                    "Failed to check report existence. Bucket: {}, Object key: {}",
                    s3Properties.getBucketName(),
                    objectKey,
                    exception
            );

            throw new ReportStorageException(
                    "Unable to verify report existence in storage",
                    exception
            );

        } catch (SdkException exception) {

            log.error(
                    "Storage communication failed. Object key: {}",
                    objectKey,
                    exception
            );

            throw new ReportStorageException(
                    "Unable to communicate with report storage",
                    exception
            );
        }
    }

    public ResponseInputStream<GetObjectResponse> openReportStream(
            String objectKey) {

        validateObjectKey(objectKey);

        try {

            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(s3Properties.getBucketName())
                    .key(objectKey)
                    .build();

            ResponseInputStream<GetObjectResponse> response =
                    s3Client.getObject(request);

            log.debug(
                    "Report stream opened successfully. Bucket: {}, "
                            + "Object key: {}, File size: {} bytes",
                    s3Properties.getBucketName(),
                    objectKey,
                    response.response().contentLength()
            );

            return response;

        } catch (SdkException exception) {

            log.error(
                    "Failed to open report stream. Bucket: {}, Object key: {}",
                    s3Properties.getBucketName(),
                    objectKey,
                    exception
            );

            throw new ReportStorageException(
                    "Unable to open report stream from storage",
                    exception
            );
        }
    }



}