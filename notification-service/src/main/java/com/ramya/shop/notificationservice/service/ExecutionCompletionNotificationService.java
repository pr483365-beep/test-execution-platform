package com.ramya.shop.notificationservice.service;

import com.ramya.shop.notificationservice.client.ExecutionServiceClient;
import com.ramya.shop.notificationservice.client.ReportingServiceClient;
import com.ramya.shop.notificationservice.client.UserServiceClient;
import com.ramya.shop.notificationservice.dto.ExecutionResponse;
import com.ramya.shop.notificationservice.dto.ExecutionServiceApiResponse;
import com.ramya.shop.notificationservice.dto.RenderedEmailTemplate;
import com.ramya.shop.notificationservice.dto.UserResponse;
import com.ramya.shop.notificationservice.entity.SentNotification;
import com.ramya.shop.notificationservice.event.ReportGeneratedEvent;
import com.ramya.shop.notificationservice.exception.InvalidNotificationEventException;
import com.ramya.shop.notificationservice.repository.SentNotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExecutionCompletionNotificationService {

    private final ReportingServiceClient reportingServiceClient;

    private final ExecutionServiceClient executionServiceClient;

    private final UserServiceClient userServiceClient;

    private final EmailService emailService;

    private final SentNotificationRepository
            sentNotificationRepository;

    private final EmailTemplateRenderer emailTemplateRenderer;

    private static final String TEMPLATE_CODE =
            "EXECUTION_COMPLETED";

    private static final long MAX_ATTACHMENT_SIZE =
            10 * 1024 * 1024L;

    public void processReportGeneratedEvent(
            ReportGeneratedEvent event) {

        validateEvent(event);

        if (!"AUTOMATIC".equals(event.generationType())
                || !"SUMMARY".equals(event.reportType())) {

            log.info(
                    "Ignoring non-automatic summary report event. " +
                            "Report ID: {}",
                    event.reportId()
            );

            return;
        }

        String notificationKey =
                buildNotificationKey(event);

        if (sentNotificationRepository
                .existsByNotificationKey(notificationKey)) {

            log.info(
                    "Execution completion notification already sent. " +
                            "Execution ID: {}",
                    event.executionId()
            );

            return;
        }

        ExecutionResponse execution =
                getExecutionDetails(event);

        if (execution.getExecutionRevision()
                > event.executionRevision()) {

            log.warn(
                    "Ignoring stale report notification. " +
                            "Execution ID: {}, Report revision: {}",
                    event.executionId(),
                    event.executionRevision()
            );

            return;
        }

        if (execution.getExecutionRevision()
                < event.executionRevision()) {

            throw new IllegalStateException(
                    "Execution revision is older than report revision"
            );
        }

        if (!Objects.equals(
                execution.getStartedBy(),
                event.requestedBy()
        )) {

            throw new InvalidNotificationEventException(
                    "Report recipient does not match execution owner"
            );
        }

        UserResponse user =
                getRecipient(event.requestedBy());

        Map<String, String> placeholders =
                buildPlaceholders(execution, user);

        RenderedEmailTemplate renderedTemplate =
                emailTemplateRenderer.renderTemplate(
                        TEMPLATE_CODE,
                        placeholders
                );

        byte[] reportContent =
                downloadReport(event);

        emailService.sendEmailWithAttachment(
                user.getEmail(),
                renderedTemplate.getSubject(),
                renderedTemplate.getBody(),
                event.reportName(),
                reportContent
        );

        saveSentNotification(
                event,
                notificationKey
        );

        log.info(
                "Execution completion email sent. " +
                        "Execution ID: {}, Report ID: {}",
                event.executionId(),
                event.reportId()
        );
    }

    private void validateEvent(
            ReportGeneratedEvent event) {

        if (event == null) {

            throw new InvalidNotificationEventException(
                    "Report generated event cannot be null"
            );
        }

        if (!StringUtils.hasText(event.eventId())) {

            throw new InvalidNotificationEventException(
                    "Event ID is required"
            );
        }

        if (event.reportId() == null
                || event.reportId() <= 0) {

            throw new InvalidNotificationEventException(
                    "Invalid report ID"
            );
        }

        if (event.executionId() == null
                || event.executionId() <= 0) {

            throw new InvalidNotificationEventException(
                    "Invalid execution ID"
            );
        }

        if (event.executionRevision() == null
                || event.executionRevision() <= 0) {

            throw new InvalidNotificationEventException(
                    "Invalid execution revision"
            );
        }

        if (event.requestedBy() == null
                || event.requestedBy() <= 0) {

            throw new InvalidNotificationEventException(
                    "Invalid notification recipient"
            );
        }

        if (!StringUtils.hasText(event.reportName())
                || !event.reportName().matches(
                "[a-zA-Z0-9_-]+\\.pdf"
        )) {

            throw new InvalidNotificationEventException(
                    "Invalid report file name"
            );
        }

        if (event.fileSize() == null
                || event.fileSize() <= 0) {

            throw new InvalidNotificationEventException(
                    "Invalid report file size"
            );
        }

        if (event.fileSize() > MAX_ATTACHMENT_SIZE) {

            throw new InvalidNotificationEventException(
                    "Report exceeds maximum email attachment size"
            );
        }
    }

    private ExecutionResponse getExecutionDetails(
            ReportGeneratedEvent event) {

        ExecutionServiceApiResponse<ExecutionResponse>
                response =
                executionServiceClient.getExecutionById(
                        event.executionId()
                );

        if (response == null
                || !Objects.equals(response.getStatus(), 200)
                || response.getData() == null) {

            throw new IllegalStateException(
                    "Unable to retrieve execution details"
            );
        }

        ExecutionResponse execution = response.getData();

        if (!Objects.equals(
                execution.getId(),
                event.executionId()
        ) || execution.getExecutionRevision() == null) {

            throw new IllegalStateException(
                    "Invalid execution metadata received"
            );
        }

        return execution;
    }

    private UserResponse getRecipient(Long userId) {

        UserResponse user =
                userServiceClient.getUserById(userId);

        if (user == null
                || !Objects.equals(user.getId(), userId)
                || !StringUtils.hasText(user.getName())
                || !StringUtils.hasText(user.getEmail())) {

            throw new IllegalStateException(
                    "Unable to retrieve notification recipient"
            );
        }

        return user;
    }

    private byte[] downloadReport(
            ReportGeneratedEvent event) {

        ResponseEntity<byte[]> response =
                reportingServiceClient.downloadReport(
                        event.reportId()
                );

        if (response == null
                || !response.getStatusCode().is2xxSuccessful()
                || response.getBody() == null
                || response.getBody().length == 0) {

            throw new IllegalStateException(
                    "Unable to download generated report"
            );
        }

        MediaType contentType =
                response.getHeaders().getContentType();

        if (contentType == null
                || !MediaType.APPLICATION_PDF
                .isCompatibleWith(contentType)) {

            throw new IllegalStateException(
                    "Downloaded report is not a PDF"
            );
        }

        byte[] content = response.getBody();

        if (content.length > MAX_ATTACHMENT_SIZE) {

            throw new InvalidNotificationEventException(
                    "Downloaded report exceeds attachment size limit"
            );
        }

        if (content.length != event.fileSize()) {

            throw new IllegalStateException(
                    "Downloaded report size mismatch"
            );
        }

        return content;
    }

    private Map<String, String> buildPlaceholders(
            ExecutionResponse execution,
            UserResponse user) {

        Map<String, String> placeholders =
                new HashMap<>();

        placeholders.put(
                "userName",
                user.getName()
        );

        placeholders.put(
                "executionId",
                String.valueOf(execution.getId())
        );

        placeholders.put(
                "executionName",
                execution.getExecutionName()
        );

        placeholders.put(
                "environment",
                execution.getEnvironment()
        );

        placeholders.put(
                "status",
                execution.getStatus()
        );

        placeholders.put(
                "totalTestCases",
                String.valueOf(execution.getTotalTestCases())
        );

        placeholders.put(
                "passedCount",
                String.valueOf(execution.getPassedCount())
        );

        placeholders.put(
                "failedCount",
                String.valueOf(execution.getFailedCount())
        );

        placeholders.put(
                "blockedCount",
                String.valueOf(execution.getBlockedCount())
        );

        placeholders.put(
                "completedAt",
                execution.getCompletedAt()
        );

        return placeholders;
    }

    private String buildNotificationKey(
            ReportGeneratedEvent event) {

        return TEMPLATE_CODE
                + ":"
                + event.executionId()
                + ":"
                + event.executionRevision();
    }

    private void saveSentNotification(
            ReportGeneratedEvent event,
            String notificationKey) {

        SentNotification notification =
                new SentNotification();

        notification.setNotificationKey(notificationKey);

        notification.setEventId(event.eventId());

        notification.setExecutionId(event.executionId());

        notification.setReportId(event.reportId());

        notification.setRecipientId(event.requestedBy());

        notification.setNotificationType(TEMPLATE_CODE);

        sentNotificationRepository.saveAndFlush(notification);
    }
}