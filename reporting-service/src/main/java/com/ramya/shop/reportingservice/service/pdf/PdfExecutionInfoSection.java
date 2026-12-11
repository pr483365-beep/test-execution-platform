package com.ramya.shop.reportingservice.service.pdf;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;

import com.ramya.shop.reportingservice.dto.execution.TestExecutionResponse;
import com.ramya.shop.reportingservice.entity.ExecutionReport;

import org.springframework.stereotype.Component;

@Component
public class PdfExecutionInfoSection {

    public void addSection(
            Document document,
            TestExecutionResponse execution,
            ExecutionReport report)
            throws DocumentException {

        document.add(
                new Paragraph(
                        "1. Execution Information",
                        PdfStyles.sectionHeadingFont()
                )
        );

        PdfPTable table =
                PdfTableUtils.createTable(2);

        table.setWidths(new float[]{1f, 2f});

        PdfTableUtils.addKeyValueRow(
                table, "Execution ID",
                execution.getId()
        );

        PdfTableUtils.addKeyValueRow(
                table, "Execution Name",
                execution.getExecutionName()
        );

        PdfTableUtils.addKeyValueRow(
                table, "Project ID",
                execution.getProjectId()
        );

        PdfTableUtils.addKeyValueRow(
                table, "Test Suite ID",
                execution.getTestSuiteId()
        );

        PdfTableUtils.addKeyValueRow(
                table, "Environment",
                execution.getEnvironment()
        );

        table.addCell(
                PdfTableUtils.createLabelCell(
                        "Execution Status"
                )
        );

        table.addCell(
                PdfTableUtils.createStatusCell(
                        execution.getStatus(), false
                )
        );

        PdfTableUtils.addKeyValueRow(
                table, "Started By",
                execution.getStartedBy()
        );

        PdfTableUtils.addKeyValueRow(
                table, "Started At",
                PdfFormatUtils.formatDateTime(
                        execution.getStartedAt()
                )
        );

        PdfTableUtils.addKeyValueRow(
                table, "Completed At",
                PdfFormatUtils.formatDateTime(
                        execution.getCompletedAt()
                )
        );

        PdfTableUtils.addKeyValueRow(
                table, "Duration",
                PdfFormatUtils.formatDuration(
                        execution.getStartedAt(),
                        execution.getCompletedAt()
                )
        );

        PdfTableUtils.addKeyValueRow(
                table, "Execution Revision",
                execution.getExecutionRevision()
        );

        PdfTableUtils.addKeyValueRow(
                table, "Report Version",
                report.getVersion()
        );

        if ("ABORTED".equals(execution.getStatus())) {

            PdfTableUtils.addKeyValueRow(
                    table, "Aborted By",
                    execution.getAbortedBy()
            );

            PdfTableUtils.addKeyValueRow(
                    table, "Abort Reason",
                    execution.getAbortReason()
            );
        }

        document.add(table);
    }
}