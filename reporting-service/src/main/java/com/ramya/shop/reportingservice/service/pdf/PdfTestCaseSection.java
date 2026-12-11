package com.ramya.shop.reportingservice.service.pdf;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;

import com.ramya.shop.reportingservice.dto.execution.TestExecutionResultResponse;
import com.ramya.shop.reportingservice.exception.ReportGenerationException;

import org.springframework.stereotype.Component;

@Component
public class PdfTestCaseSection {

    public void addTestCase(
            Document document,
            TestExecutionResultResponse testCase,
            int testCaseNumber)
            throws DocumentException {

        if (testCase == null) {
            throw new ReportGenerationException(
                    "Test case result must not be null"
            );
        }

        Paragraph heading = new Paragraph(
                "4." + testCaseNumber + " "
                        + PdfFormatUtils.formatValue(
                        testCase.getTestCaseTitle()
                ),
                PdfStyles.sectionHeadingFont()
        );

        heading.setSpacingBefore(12f);
        heading.setSpacingAfter(5f);

        document.add(heading);

        PdfPTable table = PdfTableUtils.createTable(2);

        table.setWidths(new float[]{1f, 2f});

        PdfTableUtils.addKeyValueRow(
                table, "Test Case ID",
                testCase.getTestCaseId()
        );

        PdfTableUtils.addKeyValueRow(
                table, "Description",
                testCase.getDescription()
        );

        PdfTableUtils.addKeyValueRow(
                table, "Preconditions",
                testCase.getPreconditions()
        );

        table.addCell(
                PdfTableUtils.createLabelCell("Status")
        );

        table.addCell(
                PdfTableUtils.createStatusCell(
                        testCase.getStatus(), false
                )
        );

        PdfTableUtils.addKeyValueRow(
                table, "Actual Result",
                testCase.getActualResult()
        );

        PdfTableUtils.addKeyValueRow(
                table, "Comments",
                testCase.getComments()
        );

        PdfTableUtils.addKeyValueRow(
                table, "Executed By",
                testCase.getExecutedBy()
        );

        PdfTableUtils.addKeyValueRow(
                table, "Executed At",
                PdfFormatUtils.formatDateTime(
                        testCase.getExecutedAt()
                )
        );

        document.add(table);
    }
}