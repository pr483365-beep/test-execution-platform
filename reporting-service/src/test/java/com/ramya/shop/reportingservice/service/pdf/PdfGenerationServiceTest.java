package com.ramya.shop.reportingservice.service.pdf;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.ramya.shop.reportingservice.dto.execution.TestExecutionResultDetailsResponse;
import com.ramya.shop.reportingservice.dto.execution.TestExecutionResultResponse;
import com.ramya.shop.reportingservice.dto.execution.TestStepExecutionResultResponse;
import com.ramya.shop.reportingservice.exception.ReportGenerationException;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

import com.ramya.shop.reportingservice.dto.execution.TestExecutionResponse;
import com.ramya.shop.reportingservice.entity.ExecutionReport;
import com.ramya.shop.reportingservice.enums.ReportType;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

class PdfGenerationServiceTest {

    @Test
    void shouldGenerateExecutionInformationPdf()
            throws Exception {

        PdfGenerationService service =
                new PdfGenerationService(
                        new PdfExecutionInfoSection(),
                        new ExecutionSummaryCalculator(),
                        new PdfSummarySection(),
                        new PdfChartSection(
                                new PdfChartService()
                        ),
                        new PdfDetailedResultsSection(
                                new PdfTestCaseSection()
                        )
                );

        TestExecutionResponse execution = new TestExecutionResponse();

        execution.setId(101L);
        execution.setProjectId(10L);
        execution.setTestSuiteId(25L);
        execution.setExecutionName("Regression Testing");
        execution.setEnvironment("QA");
        execution.setStatus("FAILED");
        execution.setStartedBy(1L);
        execution.setExecutionRevision(1L);
        execution.setTotalTestCases(20);
        execution.setPassedCount(14);
        execution.setFailedCount(3);
        execution.setBlockedCount(2);

        execution.setStartedAt(
                LocalDateTime.of(2026, 11, 28, 10, 0)
        );

        execution.setCompletedAt(
                LocalDateTime.of(2026, 11, 28, 11, 30)
        );

        ExecutionReport report = new ExecutionReport();

        report.setExecutionId(101L);
        report.setExecutionRevision(1L);
        report.setReportType(ReportType.SUMMARY);
        report.setVersion(1);
        report.setReportName(
                "execution-101-summary-v1.pdf"
        );

        byte[] pdfBytes =
                service.generateReport(
                        execution,
                        report,
                        null
                );

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 0);

        PdfReader reader = new PdfReader(pdfBytes);

        try {

            assertTrue(reader.getNumberOfPages() >= 1);

        } finally {

            reader.close();
        }

        Path outputPath = Path.of(
                "target",
                "execution-information-report.pdf"
        );

        Files.createDirectories(outputPath.getParent());

        Files.write(outputPath, pdfBytes);

        System.out.println(
                "PDF generated at: "
                        + outputPath.toAbsolutePath()
        );
    }

    @Test
    void shouldGenerateValidPdf() throws Exception {

        PdfGenerationService service =
                new PdfGenerationService(
                        new PdfExecutionInfoSection(),
                        new ExecutionSummaryCalculator(),
                        new PdfSummarySection(),
                        new PdfChartSection(
                                new PdfChartService()
                        ),
                        new PdfDetailedResultsSection(
                                new PdfTestCaseSection()
                        )
                );

        byte[] pdfBytes = service.generateSamplePdf();

        assertNotNull(pdfBytes);

        assertTrue(pdfBytes.length > 0);

        PdfReader reader = new PdfReader(pdfBytes);

        try {

            assertEquals(1, reader.getNumberOfPages());

        } finally {

            reader.close();
        }

        Path outputPath =
                Path.of("target", "sample-execution-report.pdf");

        Files.createDirectories(outputPath.getParent());

        Files.write(outputPath, pdfBytes);

        System.out.println(
                "PDF generated at: "
                        + outputPath.toAbsolutePath()
        );

        System.out.println(
                "PDF size: " + pdfBytes.length + " bytes"
        );
    }

    private PdfGenerationService createPdfGenerationService() {

        return new PdfGenerationService(
                new PdfExecutionInfoSection(),
                new ExecutionSummaryCalculator(),
                new PdfSummarySection(),
                new PdfChartSection(
                        new PdfChartService()
                ),
                new PdfDetailedResultsSection(
                        new PdfTestCaseSection()
                )
        );
    }

    private TestExecutionResponse createExecution() {

        TestExecutionResponse execution =
                new TestExecutionResponse();

        execution.setId(101L);
        execution.setProjectId(10L);
        execution.setTestSuiteId(25L);
        execution.setExecutionName("Regression Testing");
        execution.setEnvironment("QA");
        execution.setStatus("FAILED");
        execution.setStartedBy(1L);
        execution.setExecutionRevision(1L);

        execution.setStartedAt(
                LocalDateTime.of(2026, 11, 28, 10, 0)
        );

        execution.setCompletedAt(
                LocalDateTime.of(2026, 11, 28, 11, 30)
        );

        execution.setTotalTestCases(3);
        execution.setPassedCount(1);
        execution.setFailedCount(1);
        execution.setBlockedCount(0);

        return execution;
    }

    private ExecutionReport createReport(ReportType reportType) {

        ExecutionReport report = new ExecutionReport();

        report.setExecutionId(101L);
        report.setExecutionRevision(1L);
        report.setReportType(reportType);
        report.setVersion(1);

        report.setReportName(
                "execution-101-"
                        + reportType.name().toLowerCase(
                        java.util.Locale.ROOT
                )
                        + "-v1.pdf"
        );

        return report;
    }

    private TestExecutionResultDetailsResponse createTestCaseResult(
            Long testCaseId,
            String title,
            String status,
            String actualResult,
            String comments) {

        TestExecutionResultResponse testCase =
                new TestExecutionResultResponse();

        testCase.setId(testCaseId);
        testCase.setExecutionId(101L);
        testCase.setTestCaseId(testCaseId);
        testCase.setTestCaseTitle(title);
        testCase.setStatus(status);
        testCase.setActualResult(actualResult);
        testCase.setComments(comments);

        if (!"NOT_RUN".equals(status)) {

            testCase.setExecutedBy(1L);

            testCase.setExecutedAt(
                    LocalDateTime.of(2026, 11, 28, 10, 30)
            );
        }

        TestExecutionResultDetailsResponse details =
                new TestExecutionResultDetailsResponse();

        details.setTestCaseResult(testCase);
        details.setSteps(List.of());

        return details;
    }

    private List<TestExecutionResultDetailsResponse>
    createTestCaseResults() {

        return List.of(

                createTestCaseResult(
                        201L,
                        "Validate Login",
                        "PASS",
                        "Dashboard opened successfully",
                        "Working as expected"
                ),

                createTestCaseResult(
                        202L,
                        "Validate Checkout",
                        "FAIL",
                        "Payment gateway timeout",
                        "Requires investigation"
                ),

                createTestCaseResult(
                        203L,
                        "Validate Logout",
                        "NOT_RUN",
                        null,
                        null
                )
        );
    }

    private String extractPdfText(byte[] pdfBytes)
            throws Exception {

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 0);

        PdfReader reader = new PdfReader(pdfBytes);

        try {

            PdfTextExtractor extractor =
                    new PdfTextExtractor(reader);

            StringBuilder content = new StringBuilder();

            for (int page = 1;
                 page <= reader.getNumberOfPages();
                 page++) {

                content.append(
                        extractor.getTextFromPage(page)
                );

                content.append("\n");
            }

            return content.toString();

        } finally {

            reader.close();
        }
    }

    @Test
    void shouldGenerateSummaryReportWithoutDetailedResults()
            throws Exception {

        PdfGenerationService service =
                createPdfGenerationService();

        byte[] pdfBytes = service.generateReport(
                createExecution(),
                createReport(ReportType.SUMMARY),
                createTestCaseResults()
        );

        String content = extractPdfText(pdfBytes);

        assertTrue(content.contains("SUMMARY REPORT"));

        assertTrue(content.contains("Execution Information"));

        assertTrue(content.contains("Execution Summary"));

        assertTrue(content.contains("Execution Statistics"));

        assertFalse(content.contains(
                "Detailed Test Case Results"
        ));

        assertFalse(content.contains("Validate Login"));

        assertFalse(content.contains("Validate Checkout"));
    }

    @Test
    void shouldGenerateDetailedReportWithTestCaseResults()
            throws Exception {

        PdfGenerationService service =
                createPdfGenerationService();

        byte[] pdfBytes = service.generateReport(
                createExecution(),
                createReport(ReportType.DETAILED),
                createTestCaseResults()
        );

        String content = extractPdfText(pdfBytes);

        assertTrue(content.contains("DETAILED REPORT"));

        assertTrue(content.contains("Execution Summary"));

        assertTrue(content.contains(
                "Detailed Test Case Results"
        ));

        assertTrue(content.contains("Validate Login"));

        assertTrue(content.contains("Validate Checkout"));

        assertTrue(content.contains("Validate Logout"));

        assertTrue(content.contains(
                "Dashboard opened successfully"
        ));

        assertTrue(content.contains(
                "Payment gateway timeout"
        ));

        assertTrue(content.contains(
                "Requires investigation"
        ));

        assertTrue(content.contains("NOT_RUN"));

        java.nio.file.Path outputPath =
                java.nio.file.Path.of(
                        "target",
                        "detailed-execution-report.pdf"
                );

        java.nio.file.Files.createDirectories(
                outputPath.getParent()
        );

        java.nio.file.Files.write(outputPath, pdfBytes);

        System.out.println(
                "Detailed PDF generated at: "
                        + outputPath.toAbsolutePath()
        );
    }

    @Test
    void shouldExcludeIndividualTestStepResults()
            throws Exception {

        PdfGenerationService service =
                createPdfGenerationService();

        List<TestExecutionResultDetailsResponse> results =
                createTestCaseResults();

        TestStepExecutionResultResponse step =
                new TestStepExecutionResultResponse();

        step.setStepNumber(1);

        step.setAction("UNIQUE_STEP_ACTION_123");

        step.setExpectedResult(
                "UNIQUE_STEP_EXPECTED_RESULT_123"
        );

        step.setActualResult(
                "UNIQUE_STEP_ACTUAL_RESULT_123"
        );

        step.setStatus("PASS");

        results.get(0).setSteps(List.of(step));

        byte[] pdfBytes = service.generateReport(
                createExecution(),
                createReport(ReportType.DETAILED),
                results
        );

        String content = extractPdfText(pdfBytes);

        assertTrue(content.contains("Validate Login"));

        assertFalse(content.contains("Test Step Results"));

        assertFalse(content.contains(
                "UNIQUE_STEP_ACTION_123"
        ));

        assertFalse(content.contains(
                "UNIQUE_STEP_EXPECTED_RESULT_123"
        ));

        assertFalse(content.contains(
                "UNIQUE_STEP_ACTUAL_RESULT_123"
        ));
    }

    @Test
    void shouldRejectDetailedReportWithoutTestCaseResults() {

        PdfGenerationService service =
                createPdfGenerationService();

        ReportGenerationException exception =
                assertThrows(
                        ReportGenerationException.class,
                        () -> service.generateReport(
                                createExecution(),
                                createReport(ReportType.DETAILED),
                                null
                        )
                );

        assertEquals(
                "Test case results are required for detailed report",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectMismatchedTestCaseCount() {

        PdfGenerationService service =
                createPdfGenerationService();

        ReportGenerationException exception =
                assertThrows(
                        ReportGenerationException.class,
                        () -> service.generateReport(
                                createExecution(),
                                createReport(ReportType.DETAILED),
                                List.of()
                        )
                );

        assertEquals(
                "Test case results count does not match execution summary",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectMismatchedExecutionRevision() {

        PdfGenerationService service =
                createPdfGenerationService();

        TestExecutionResponse execution =
                createExecution();

        execution.setExecutionRevision(2L);

        ExecutionReport report =
                createReport(ReportType.SUMMARY);

        ReportGenerationException exception =
                assertThrows(
                        ReportGenerationException.class,
                        () -> service.generateReport(
                                execution,
                                report,
                                null
                        )
                );

        assertEquals(
                "Execution data does not match report metadata",
                exception.getMessage()
        );
    }

    @Test
    void shouldIncludeHeaderAndFooterInSummaryReport()
            throws Exception {

        PdfGenerationService service =
                createPdfGenerationService();

        byte[] pdfBytes = service.generateReport(
                createExecution(),
                createReport(ReportType.SUMMARY),
                null
        );

        assertHeaderAndFooterOnEveryPage(pdfBytes);
    }

    @Test
    void shouldIncludeHeaderAndFooterOnEveryDetailedReportPage()
            throws Exception {

        PdfGenerationService service =
                createPdfGenerationService();

        TestExecutionResponse execution =
                createExecution();

        execution.setStatus("PASSED");
        execution.setTotalTestCases(30);
        execution.setPassedCount(30);
        execution.setFailedCount(0);
        execution.setBlockedCount(0);

        List<TestExecutionResultDetailsResponse> results =
                new ArrayList<>();

        for (int i = 1; i <= 30; i++) {

            results.add(
                    createTestCaseResult(
                            200L + i,
                            "Validate Test Case " + i,
                            "PASS",
                            "Execution successful",
                            "Working as expected"
                    )
            );
        }

        byte[] pdfBytes = service.generateReport(
                execution,
                createReport(ReportType.DETAILED),
                results
        );

        PdfReader reader = new PdfReader(pdfBytes);

        try {

            assertTrue(
                    reader.getNumberOfPages() > 1,
                    "Detailed report should contain multiple pages"
            );

        } finally {

            reader.close();
        }

        assertHeaderAndFooterOnEveryPage(pdfBytes);
    }

    private void assertHeaderAndFooterOnEveryPage(
            byte[] pdfBytes) throws Exception {

        assertNotNull(pdfBytes);

        assertTrue(pdfBytes.length > 0);

        PdfReader reader = new PdfReader(pdfBytes);

        try {

            PdfTextExtractor extractor =
                    new PdfTextExtractor(reader);

            int totalPages = reader.getNumberOfPages();

            assertTrue(totalPages > 0);

            for (int page = 1; page <= totalPages; page++) {

                String content = extractor.getTextFromPage(page);

                assertTrue(
                        content.contains("TEST EXECUTION PLATFORM"),
                        "Header missing on page " + page
                );

                assertTrue(
                        content.contains("Execution #101"),
                        "Execution ID missing on page " + page
                );

                assertTrue(
                        content.contains(
                                "Test Execution & Automation Platform"
                        ),
                        "Footer missing on page " + page
                );

                assertTrue(
                        java.util.regex.Pattern.compile(
                                "Page\\s+" + page + "\\b"
                        ).matcher(content).find(),
                        "Incorrect page number on page " + page
                );
            }

        } finally {

            reader.close();
        }
    }
}