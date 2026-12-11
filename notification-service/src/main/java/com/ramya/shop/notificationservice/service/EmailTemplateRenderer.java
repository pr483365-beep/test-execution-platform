package com.ramya.shop.notificationservice.service;

import com.ramya.shop.notificationservice.dto.RenderedEmailTemplate;
import com.ramya.shop.notificationservice.entity.EmailTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class EmailTemplateRenderer {

    private final EmailTemplateService emailTemplateService;

    private static final Pattern PLACEHOLDER_PATTERN =
            Pattern.compile("\\{\\{(\\w+)\\}\\}");

    public RenderedEmailTemplate renderTemplate(
            String templateCode,
            Map<String, String> placeholders) {

        EmailTemplate template =
                emailTemplateService.getActiveTemplate(
                        templateCode
                );

        String subject = renderSubject(
                template.getSubject(),
                placeholders
        );

        String body = renderBody(
                template.getBody(),
                placeholders
        );

        return new RenderedEmailTemplate(
                subject,
                body
        );
    }

    public String renderSubject(
            String template,
            Map<String, String> placeholders) {

        String subject = render(
                template,
                placeholders,
                false
        );

        if (subject.contains("\r")
                || subject.contains("\n")) {

            throw new IllegalArgumentException(
                    "Email subject cannot contain newline characters"
            );
        }

        return subject;
    }

    public String renderBody(
            String template,
            Map<String, String> placeholders) {

        return render(
                template,
                placeholders,
                true
        );
    }

    private String render(
            String template,
            Map<String, String> placeholders,
            boolean escapeHtml) {

        if (template == null || template.isBlank()) {

            throw new IllegalArgumentException(
                    "Email template cannot be empty"
            );
        }

        if (placeholders == null) {

            throw new IllegalArgumentException(
                    "Template placeholders cannot be null"
            );
        }

        Matcher matcher =
                PLACEHOLDER_PATTERN.matcher(template);

        StringBuilder result =
                new StringBuilder();

        while (matcher.find()) {

            String placeholderName =
                    matcher.group(1);

            String value =
                    placeholders.get(placeholderName);

            if (value == null) {

                throw new IllegalArgumentException(
                        "Missing template placeholder: "
                                + placeholderName
                );
            }

            if (escapeHtml) {

                value = HtmlUtils.htmlEscape(value);
            }

            matcher.appendReplacement(
                    result,
                    Matcher.quoteReplacement(value)
            );
        }

        matcher.appendTail(result);

        return result.toString();
    }
}