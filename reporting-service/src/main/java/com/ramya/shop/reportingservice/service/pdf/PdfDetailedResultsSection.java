package com.ramya.shop.reportingservice.service.pdf;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Paragraph;

import com.ramya.shop.reportingservice.dto.execution.TestExecutionResultDetailsResponse;
import com.ramya.shop.reportingservice.exception.ReportGenerationException;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PdfDetailedResultsSection {

    private final PdfTestCaseSection pdfTestCaseSection;

    public PdfDetailedResultsSection(
            PdfTestCaseSection pdfTestCaseSection) {

        this.pdfTestCaseSection = pdfTestCaseSection;
    }

    public void addSection(
            Document document,
            List<TestExecutionResultDetailsResponse> testCaseResults)
            throws DocumentException {

        validateTestCaseResults(testCaseResults);

        Paragraph heading = new Paragraph(
                "4. Detailed Test Case Results",
                PdfStyles.sectionHeadingFont()
        );

        heading.setSpacingBefore(15f);
        heading.setSpacingAfter(10f);

        document.add(heading);

        if (testCaseResults.isEmpty()) {

            document.add(new Paragraph(
                    "No test case results available for this execution",
                    PdfStyles.smallFont()
            ));

            return;
        }

        for (int i = 0; i < testCaseResults.size(); i++) {

            TestExecutionResultDetailsResponse result =
                    testCaseResults.get(i);

            pdfTestCaseSection.addTestCase(
                    document,
                    result.getTestCaseResult(),
                    i + 1
            );

        }
    }

    private void validateTestCaseResults(
            List<TestExecutionResultDetailsResponse> testCaseResults) {

        if (testCaseResults == null) {

            throw new ReportGenerationException(
                    "Test case results must not be null"
            );
        }

        for (TestExecutionResultDetailsResponse result
                : testCaseResults) {

            if (result == null) {

                throw new ReportGenerationException(
                        "Test case result details must not be null"
                );
            }

            if (result.getTestCaseResult() == null) {

                throw new ReportGenerationException(
                        "Test case result information must not be null"
                );
            }

            if (result.getSteps() == null) {

                throw new ReportGenerationException(
                        "Test step results must not be null"
                );
            }
        }
    }
}