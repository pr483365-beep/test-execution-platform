package com.ramya.shop.reportingservice.service.pdf;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.ramya.shop.reportingservice.dto.execution.TestExecutionResponse;
import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.exception.ReportGenerationException;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.Objects;
import com.ramya.shop.reportingservice.service.pdf.model.ExecutionSummary;
import com.ramya.shop.reportingservice.dto.execution.TestExecutionResultDetailsResponse;
import com.ramya.shop.reportingservice.enums.ReportType;

import java.util.List;

@Service
public class PdfGenerationService {

    private final PdfExecutionInfoSection pdfExecutionInfoSection;

    private final ExecutionSummaryCalculator executionSummaryCalculator;

    private final PdfSummarySection pdfSummarySection;
    private final PdfChartSection pdfChartSection;
    private final PdfDetailedResultsSection pdfDetailedResultsSection;

    public PdfGenerationService(
            PdfExecutionInfoSection pdfExecutionInfoSection,
            ExecutionSummaryCalculator executionSummaryCalculator,
            PdfSummarySection pdfSummarySection,
            PdfChartSection pdfChartSection,
            PdfDetailedResultsSection pdfDetailedResultsSection) {

        this.pdfExecutionInfoSection = pdfExecutionInfoSection;

        this.executionSummaryCalculator = executionSummaryCalculator;

        this.pdfSummarySection = pdfSummarySection;

        this.pdfChartSection = pdfChartSection;

        this.pdfDetailedResultsSection = pdfDetailedResultsSection;
    }


    public byte[] generateSamplePdf() {

        ByteArrayOutputStream outputStream =
                new ByteArrayOutputStream();

        Document document = new Document(PageSize.A4);

        try {

            PdfWriter.getInstance(
                    document, outputStream
            );

            document.open();

            Paragraph title = new Paragraph(
                    "Test Execution Report",
                    PdfStyles.titleFont()
            );

            title.setAlignment(Element.ALIGN_CENTER);

            title.setSpacingAfter(20f);

            document.add(title);

            document.add(
                    new Paragraph(
                            "Test Case Results",
                            PdfStyles.sectionHeadingFont()
                    )
            );

            PdfPTable table = PdfTableUtils.createTable(3);

            table.addCell(
                    PdfTableUtils.createHeaderCell("Test Case ID")
            );

            table.addCell(
                    PdfTableUtils.createHeaderCell("Test Case Name")
            );

            table.addCell(
                    PdfTableUtils.createHeaderCell("Status")
            );

            table.setHeaderRows(1);

            table.addCell(
                    PdfTableUtils.createDataCell("101", false)
            );

            table.addCell(
                    PdfTableUtils.createDataCell(
                            "Validate Login", false
                    )
            );

            table.addCell(
                    PdfTableUtils.createStatusCell("PASS", false)
            );

            table.addCell(
                    PdfTableUtils.createDataCell("102", true)
            );

            table.addCell(
                    PdfTableUtils.createDataCell(
                            "Validate Checkout", true
                    )
            );

            table.addCell(
                    PdfTableUtils.createStatusCell("FAIL", true)
            );

            table.addCell(
                    PdfTableUtils.createDataCell("103", false)
            );

            table.addCell(
                    PdfTableUtils.createDataCell(
                            "Validate Payment", false
                    )
            );

            table.addCell(
                    PdfTableUtils.createStatusCell("BLOCKED", false)
            );

            document.add(table);

            document.close();

            return outputStream.toByteArray();

        } catch (DocumentException exception) {

            throw new ReportGenerationException(
                    "Unable to generate PDF document",
                    exception
            );

        } finally {

            if (document.isOpen()) {
                document.close();
            }
        }
    }

    public byte[] generateReport(
            TestExecutionResponse execution,
            ExecutionReport report,
            List<TestExecutionResultDetailsResponse> testCaseResults) {

        validateReportData(
                execution,
                report,
                testCaseResults
        );

        ByteArrayOutputStream outputStream =
                new ByteArrayOutputStream();

        Document document =
                new Document(PageSize.A4, 36, 36, 60, 60);

        try {

            PdfWriter writer =
                    PdfWriter.getInstance(document, outputStream);

            writer.setPageEvent(
                    new PdfHeaderFooterEvent(execution.getId())
            );

            document.addTitle(report.getReportName());

            document.addAuthor(
                    "Test Execution & Automation Platform"
            );

            document.open();

            addReportTitle(document, report);

            pdfExecutionInfoSection.addSection(
                    document,
                    execution,
                    report
            );

            ExecutionSummary summary =
                    executionSummaryCalculator.calculate(execution);

            pdfSummarySection.addSection(
                    document,
                    summary
            );

            pdfChartSection.addSection(
                    document,
                    summary
            );

            if (ReportType.DETAILED == report.getReportType()) {

                pdfDetailedResultsSection.addSection(
                        document,
                        testCaseResults
                );
            }

            document.close();

            return outputStream.toByteArray();

        } catch (ReportGenerationException exception) {

            throw exception;

        } catch (Exception exception) {

            throw new ReportGenerationException(
                    "Unable to generate execution report PDF",
                    exception
            );

        } finally {

            if (document.isOpen()) {
                document.close();
            }
        }
    }
    private void addReportTitle(
            Document document,
            ExecutionReport report)
            throws DocumentException {

        Paragraph title = new Paragraph(
                "TEST EXECUTION REPORT",
                PdfStyles.titleFont()
        );

        title.setAlignment(Element.ALIGN_CENTER);

        title.setSpacingAfter(8f);

        document.add(title);

        Paragraph subtitle = new Paragraph(
                report.getReportType().name()
                        + " REPORT | Version "
                        + report.getVersion(),
                PdfStyles.smallFont()
        );

        subtitle.setAlignment(Element.ALIGN_CENTER);

        subtitle.setSpacingAfter(20f);

        document.add(subtitle);
    }

    private void validateReportData(
            TestExecutionResponse execution,
            ExecutionReport report,
            List<TestExecutionResultDetailsResponse> testCaseResults) {

        if (execution == null) {

            throw new ReportGenerationException(
                    "Execution information must not be null"
            );
        }

        if (report == null) {

            throw new ReportGenerationException(
                    "Report metadata must not be null"
            );
        }

        if (report.getReportType() == null) {

            throw new ReportGenerationException(
                    "Report type must not be null"
            );
        }

        if (execution.getId() == null ||
                execution.getExecutionRevision() == null ||
                !Objects.equals(
                        execution.getId(),
                        report.getExecutionId()
                ) ||
                !Objects.equals(
                        execution.getExecutionRevision(),
                        report.getExecutionRevision()
                )) {

            throw new ReportGenerationException(
                    "Execution data does not match report metadata"
            );
        }

        if (ReportType.DETAILED == report.getReportType()) {

            if (testCaseResults == null) {

                throw new ReportGenerationException(
                        "Test case results are required for detailed report"
                );
            }

            if (execution.getTotalTestCases() == null ||
                    execution.getTotalTestCases() != testCaseResults.size()) {

                throw new ReportGenerationException(
                        "Test case results count does not match execution summary"
                );
            }
        }
    }
}