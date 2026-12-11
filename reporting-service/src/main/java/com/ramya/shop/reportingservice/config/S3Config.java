package com.ramya.shop.reportingservice.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.http.apache.ApacheHttpClient;

import java.time.Duration;

import java.net.URI;

@Configuration
@RequiredArgsConstructor
public class S3Config {

    private final S3Properties s3Properties;

    @Bean(destroyMethod = "close")
    public S3Client s3Client() {

        S3ClientBuilder builder = S3Client.builder()

                .region(
                        Region.of(s3Properties.getRegion())
                )

                .httpClientBuilder(
                        ApacheHttpClient.builder()

                                .connectionTimeout(
                                        Duration.ofMillis(
                                                s3Properties
                                                        .getConnectionTimeoutMs()
                                        )
                                )

                                .socketTimeout(
                                        Duration.ofMillis(
                                                s3Properties
                                                        .getSocketTimeoutMs()
                                        )
                                )

                                .connectionAcquisitionTimeout(
                                        Duration.ofMillis(
                                                s3Properties
                                                        .getConnectionAcquisitionTimeoutMs()
                                        )
                                )

                                .maxConnections(
                                        s3Properties.getMaxConnections()
                                )
                )

                .overrideConfiguration(config -> config

                        .apiCallTimeout(
                                Duration.ofMillis(
                                        s3Properties.getApiCallTimeoutMs()
                                )
                        )

                        .apiCallAttemptTimeout(
                                Duration.ofMillis(
                                        s3Properties
                                                .getApiCallAttemptTimeoutMs()
                                )
                        )
                )

                .serviceConfiguration(
                        S3Configuration.builder()

                                .pathStyleAccessEnabled(
                                        s3Properties.isPathStyleAccess()
                                )

                                .build()
                );

        if (StringUtils.hasText(s3Properties.getEndpoint())) {

            validateLocalCredentials();

            builder.endpointOverride(
                    URI.create(s3Properties.getEndpoint())
            );

            builder.credentialsProvider(
                    StaticCredentialsProvider.create(
                            AwsBasicCredentials.create(
                                    s3Properties.getAccessKey(),
                                    s3Properties.getSecretKey()
                            )
                    )
            );

        } else {

            builder.credentialsProvider(
                    DefaultCredentialsProvider.create()
            );
        }

        return builder.build();
    }

    private void validateLocalCredentials() {

        if (!StringUtils.hasText(s3Properties.getAccessKey())
                || !StringUtils.hasText(s3Properties.getSecretKey())) {

            throw new IllegalStateException(
                    "Access key and secret key are required "
                            + "for custom S3 endpoint configuration"
            );
        }
    }
}