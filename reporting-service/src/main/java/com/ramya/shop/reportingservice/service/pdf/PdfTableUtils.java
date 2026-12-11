package com.ramya.shop.reportingservice.service.pdf;

import com.lowagie.text.Element;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;

public final class PdfTableUtils {

    private PdfTableUtils() {
    }

    public static PdfPTable createTable(int columns) {

        PdfPTable table = new PdfPTable(columns);

        table.setWidthPercentage(100);

        table.setSpacingBefore(10f);

        table.setSpacingAfter(10f);

        return table;
    }

    public static PdfPCell createLabelCell(String label) {

        PdfPCell cell = new PdfPCell(
                new Phrase(
                        safeText(label),
                        PdfStyles.boldFont()
                )
        );

        cell.setBackgroundColor(
                PdfStyles.LIGHT_BACKGROUND
        );

        cell.setBorderColor(PdfStyles.BORDER);

        cell.setPadding(7f);

        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);

        return cell;
    }

    public static void addKeyValueRow(
            PdfPTable table,
            String label,
            Object value) {

        table.addCell(createLabelCell(label));

        table.addCell(
                createDataCell(
                        PdfFormatUtils.formatValue(value),
                        false
                )
        );
    }

    public static PdfPCell createHeaderCell(String text) {

        PdfPCell cell = new PdfPCell(
                new Phrase(
                        safeText(text),
                        PdfStyles.tableHeaderFont()
                )
        );

        cell.setBackgroundColor(PdfStyles.PRIMARY);

        cell.setBorderColor(PdfStyles.PRIMARY);

        cell.setPadding(8f);

        cell.setHorizontalAlignment(Element.ALIGN_CENTER);

        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);

        return cell;
    }

    public static PdfPCell createDataCell(
            String text,
            boolean alternateRow) {

        PdfPCell cell = new PdfPCell(
                new Phrase(
                        safeText(text),
                        PdfStyles.normalFont()
                )
        );

        cell.setBackgroundColor(
                alternateRow
                        ? PdfStyles.LIGHT_BACKGROUND
                        : PdfStyles.WHITE
        );

        cell.setBorderColor(PdfStyles.BORDER);

        cell.setPadding(7f);

        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);

        return cell;
    }

    public static PdfPCell createStatusCell(
            String status,
            boolean alternateRow) {

        PdfPCell cell = new PdfPCell(
                new Phrase(
                        safeText(status),
                        PdfStyles.statusFont(status)
                )
        );

        cell.setBackgroundColor(
                alternateRow
                        ? PdfStyles.LIGHT_BACKGROUND
                        : PdfStyles.WHITE
        );

        cell.setBorderColor(PdfStyles.BORDER);

        cell.setPadding(7f);

        cell.setHorizontalAlignment(Element.ALIGN_CENTER);

        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);

        return cell;
    }

    private static String safeText(String text) {

        if (text == null || text.isBlank()) {
            return "-";
        }

        return text;
    }

}