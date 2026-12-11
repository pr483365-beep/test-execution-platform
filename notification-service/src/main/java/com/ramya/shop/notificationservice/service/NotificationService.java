package com.ramya.shop.notificationservice.service;

import com.ramya.shop.notificationservice.dto.RenderedEmailTemplate;
import com.ramya.shop.notificationservice.event.ExecutionStartedEvent;
import jakarta.mail.MessagingException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final EmailTemplateRenderer emailTemplateRenderer;
    private final EmailService emailService;

    public void sendExecutionStartedNotification(
            ExecutionStartedEvent event) throws MessagingException {

        Map<String, String> placeholders = new HashMap<>();

        placeholders.put("userName", event.getUserName());
        placeholders.put("executionId", String.valueOf(event.getExecutionId()));
        placeholders.put("executionName", event.getExecutionName());
        placeholders.put("environment", event.getEnvironment());
        placeholders.put("totalTestCases", String.valueOf(event.getTotalTestCases()));
        placeholders.put("status", event.getStatus());

        RenderedEmailTemplate renderedTemplate =
                emailTemplateRenderer.renderTemplate(
                        "EXECUTION_STARTED",
                        placeholders
                );

        emailService.sendEmail(
                event.getEmail(),
                renderedTemplate.getSubject(),
                renderedTemplate.getBody()
        );
    }
}