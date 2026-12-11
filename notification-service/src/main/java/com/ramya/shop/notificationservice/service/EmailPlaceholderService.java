package com.ramya.shop.notificationservice.service;

import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class EmailPlaceholderService {

    private static final Pattern PLACEHOLDER_PATTERN =
            Pattern.compile("\\{\\{(\\w+)\\}\\}");

    public String replacePlaceholders(
            String template,
            Map<String, String> placeholders,
            boolean escapeHtml) {

        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);

        StringBuilder result = new StringBuilder();

        while (matcher.find()) {

            String key = matcher.group(1);

            if (!placeholders.containsKey(key)
                    || placeholders.get(key) == null) {

                throw new IllegalArgumentException(
                        "Missing value for email placeholder: " + key
                );
            }

            String value = placeholders.get(key);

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