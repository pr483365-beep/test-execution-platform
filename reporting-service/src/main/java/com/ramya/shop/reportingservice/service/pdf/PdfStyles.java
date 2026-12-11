package com.ramya.shop.reportingservice.service.pdf;

import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;

import java.awt.Color;

public final class PdfStyles {

    private PdfStyles() {
    }

    public static final Color PRIMARY =
            Color.decode("#183451");

    public static final Color SUCCESS =
            Color.decode("#15803D");

    public static final Color FAILED =
            Color.decode("#DC2626");

    public static final Color WARNING =
            Color.decode("#B45309");

    public static final Color NEUTRAL =
            Color.decode("#64748B");

    public static final Color ABORTED =
            Color.decode("#7C3AED");

    public static final Color LIGHT_BACKGROUND =
            Color.decode("#F1F5F9");

    public static final Color TEXT =
            Color.decode("#334155");

    public static final Color BORDER =
            Color.decode("#CBD5E1");

    public static final Color WHITE = Color.WHITE;

    public static Font titleFont() {

        return FontFactory.getFont(
                FontFactory.HELVETICA,
                22,
                Font.BOLD,
                PRIMARY
        );
    }

    public static Font sectionHeadingFont() {

        return FontFactory.getFont(
                FontFactory.HELVETICA,
                14,
                Font.BOLD,
                PRIMARY
        );
    }

    public static Font normalFont() {

        return FontFactory.getFont(
                FontFactory.HELVETICA,
                10,
                Font.NORMAL,
                TEXT
        );
    }

    public static Font boldFont() {

        return FontFactory.getFont(
                FontFactory.HELVETICA,
                10,
                Font.BOLD,
                TEXT
        );
    }

    public static Font tableHeaderFont() {

        return FontFactory.getFont(
                FontFactory.HELVETICA,
                10,
                Font.BOLD,
                WHITE
        );
    }

    public static Font smallFont() {

        return FontFactory.getFont(
                FontFactory.HELVETICA,
                8,
                Font.NORMAL,
                NEUTRAL
        );
    }

    public static Color getStatusColor(String status) {

        if (status == null) {
            return NEUTRAL;
        }

        return switch (status) {

            case "PASS", "PASSED" -> SUCCESS;

            case "FAIL", "FAILED" -> FAILED;

            case "BLOCKED",
                 "COMPLETED_WITH_ISSUES" -> WARNING;

            case "ABORTED" -> ABORTED;

            case "NOT_RUN",
                 "IN_PROGRESS" -> NEUTRAL;

            default -> NEUTRAL;
        };
    }

    public static Font statusFont(String status) {

        return FontFactory.getFont(
                FontFactory.HELVETICA,
                10,
                Font.BOLD,
                getStatusColor(status)
        );
    }
}