package com.ramya.shop.reportingservice.service.pdf;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class PdfFormatUtils {

    private PdfFormatUtils() {
    }

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern(
                    "dd MMM yyyy, HH:mm:ss",
                    Locale.ENGLISH
            );

    public static String formatDateTime(
            LocalDateTime dateTime) {

        return dateTime == null
                ? "-"
                : dateTime.format(DATE_FORMATTER);
    }

    public static String formatValue(Object value) {

        if (value == null) {
            return "-";
        }

        String text = value.toString();

        return text.isBlank() ? "-" : text;
    }

    public static String formatDuration(
            LocalDateTime startedAt,
            LocalDateTime completedAt) {

        if (startedAt == null
                || completedAt == null
                || completedAt.isBefore(startedAt)) {

            return "-";
        }

        Duration duration =
                Duration.between(startedAt, completedAt);

        return String.format(
                "%dh %dm %ds",
                duration.toHours(),
                duration.toMinutesPart(),
                duration.toSecondsPart()
        );
    }
}