package com.ramya.shop.reportingservice.service.pdf;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;

import com.ramya.shop.reportingservice.service.pdf.model.ExecutionSummary;

import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class PdfSummarySection {

    public void addSection(
            Document document,
            ExecutionSummary summary)
            throws DocumentException {

        document.add(
                new Paragraph(
                        "2. Execution Summary",
                        PdfStyles.sectionHeadingFont()
                )
        );

        PdfPTable table = PdfTableUtils.createTable(2);

        table.setWidths(new float[]{2f, 1f});

        table.addCell(
                PdfTableUtils.createHeaderCell("Metric")
        );

        table.addCell(
                PdfTableUtils.createHeaderCell("Result")
        );

        table.setHeaderRows(1);

        addSummaryRow(
                table,
                "Total Test Cases",
                String.valueOf(summary.totalTestCases()),
                null,
                false
        );

        addSummaryRow(
                table,
                "Passed",
                String.valueOf(summary.passedCount()),
                "PASS",
                true
        );

        addSummaryRow(
                table,
                "Failed",
                String.valueOf(summary.failedCount()),
                "FAIL",
                false
        );

        addSummaryRow(
                table,
                "Blocked",
                String.valueOf(summary.blockedCount()),
                "BLOCKED",
                true
        );

        addSummaryRow(
                table,
                "Not Run",
                String.valueOf(summary.notRunCount()),
                "NOT_RUN",
                false
        );

        addSummaryRow(
                table,
                "Pass Percentage",
                String.format(
                        Locale.ROOT,
                        "%.2f%%",
                        summary.passPercentage()
                ),
                null,
                true
        );

        document.add(table);
    }

    private void addSummaryRow(
            PdfPTable table,
            String label,
            String value,
            String status,
            boolean alternateRow) {

        table.addCell(
                PdfTableUtils.createDataCell(
                        label, alternateRow
                )
        );

        PdfPCell valueCell = new PdfPCell(
                new Phrase(
                        value,
                        status == null
                                ? PdfStyles.boldFont()
                                : PdfStyles.statusFont(status)
                )
        );

        valueCell.setBackgroundColor(
                alternateRow
                        ? PdfStyles.LIGHT_BACKGROUND
                        : PdfStyles.WHITE
        );

        valueCell.setBorderColor(PdfStyles.BORDER);

        valueCell.setPadding(7f);

        valueCell.setHorizontalAlignment(
                Element.ALIGN_CENTER
        );

        valueCell.setVerticalAlignment(
                Element.ALIGN_MIDDLE
        );

        table.addCell(valueCell);
    }
}