package com.ramya.shop.reportingservice.service.pdf;

import com.ramya.shop.reportingservice.exception.ReportGenerationException;
import com.ramya.shop.reportingservice.service.pdf.model.ExecutionSummary;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class PdfChartServiceTest {

    private final PdfChartService pdfChartService =
            new PdfChartService();

    @Test
    void shouldGenerateChartForMixedResults()
            throws IOException {

        ExecutionSummary summary =
                new ExecutionSummary(
                        20, 14, 3, 2, 1, 70.0
                );

        byte[] chartBytes =
                pdfChartService.generateExecutionPieChart(summary);

        assertValidPng(chartBytes);
    }

    @Test
    void shouldGenerateChartWhenAllTestCasesPassed()
            throws IOException {

        ExecutionSummary summary =
                new ExecutionSummary(
                        10, 10, 0, 0, 0, 100.0
                );

        byte[] chartBytes =
                pdfChartService.generateExecutionPieChart(summary);

        assertValidPng(chartBytes);
    }

    @Test
    void shouldGenerateChartWhenAllTestCasesFailed()
            throws IOException {

        ExecutionSummary summary =
                new ExecutionSummary(
                        10, 0, 10, 0, 0, 0.0
                );

        byte[] chartBytes =
                pdfChartService.generateExecutionPieChart(summary);

        assertValidPng(chartBytes);
    }

    @Test
    void shouldGenerateChartWhenAllTestCasesNotRun()
            throws IOException {

        ExecutionSummary summary =
                new ExecutionSummary(
                        10, 0, 0, 0, 10, 0.0
                );

        byte[] chartBytes =
                pdfChartService.generateExecutionPieChart(summary);

        assertValidPng(chartBytes);
    }

    @Test
    void shouldGenerateChartForEmptyExecution()
            throws IOException {

        ExecutionSummary summary =
                new ExecutionSummary(
                        0, 0, 0, 0, 0, 0.0
                );

        byte[] chartBytes =
                pdfChartService.generateExecutionPieChart(summary);

        assertValidPng(chartBytes);
    }

    @Test
    void shouldThrowExceptionWhenSummaryIsNull() {

        ReportGenerationException exception =
                assertThrows(
                        ReportGenerationException.class,
                        () -> pdfChartService
                                .generateExecutionPieChart(null)
                );

        assertEquals(
                "Execution summary must not be null",
                exception.getMessage()
        );
    }

    private void assertValidPng(byte[] chartBytes)
            throws IOException {

        assertNotNull(chartBytes);

        assertTrue(chartBytes.length > 8);

        byte[] expectedPngSignature = {
                (byte) 137, 80, 78, 71,
                13, 10, 26, 10
        };

        for (int i = 0; i < expectedPngSignature.length; i++) {

            assertEquals(
                    expectedPngSignature[i],
                    chartBytes[i]
            );
        }

        try (ByteArrayInputStream inputStream =
                     new ByteArrayInputStream(chartBytes)) {

            BufferedImage image =
                    ImageIO.read(inputStream);

            assertNotNull(image);

            assertEquals(800, image.getWidth());

            assertEquals(500, image.getHeight());
        }
    }
}