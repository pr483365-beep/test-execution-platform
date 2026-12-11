package com.ramya.shop.reportingservice.service.pdf;

import com.ramya.shop.reportingservice.exception.ReportGenerationException;
import com.ramya.shop.reportingservice.service.pdf.model.ExecutionSummary;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartUtils;
import org.jfree.chart.JFreeChart;
import org.jfree.data.general.DefaultPieDataset;

import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.jfree.chart.plot.PiePlot;
import org.jfree.chart.labels.StandardPieSectionLabelGenerator;

import java.awt.Font;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

@Service
public class PdfChartService {

    public byte[] generateExecutionPieChart(
            ExecutionSummary summary) {

        if (summary == null) {
            throw new ReportGenerationException(
                    "Execution summary must not be null"
            );
        }

        DefaultPieDataset<String> dataset =
                createDataset(summary);

        JFreeChart chart = ChartFactory.createPieChart(
                "Test Case Execution Distribution",
                dataset,
                true,
                false,
                false
        );
        customizeChart(chart);
        if (summary.totalTestCases() == 0) {
            chart.removeLegend();
        }

        try (ByteArrayOutputStream outputStream =
                     new ByteArrayOutputStream()) {

            ChartUtils.writeChartAsPNG(
                    outputStream,
                    chart,
                    800,
                    500
            );

            return outputStream.toByteArray();

        } catch (IOException exception) {

            throw new ReportGenerationException(
                    "Unable to generate execution pie chart",
                    exception
            );
        }
    }

    private DefaultPieDataset<String> createDataset(
            ExecutionSummary summary) {

        DefaultPieDataset<String> dataset =
                new DefaultPieDataset<>();

        dataset.setValue(
                "Passed", summary.passedCount()
        );

        dataset.setValue(
                "Failed", summary.failedCount()
        );

        dataset.setValue(
                "Blocked", summary.blockedCount()
        );

        dataset.setValue(
                "Not Run", summary.notRunCount()
        );

        return dataset;
    }

    private void customizeChart(JFreeChart chart) {

        chart.setBackgroundPaint(PdfStyles.WHITE);

        chart.getTitle().setFont(
                new Font("SansSerif", Font.BOLD, 20)
        );

        chart.getTitle().setPaint(PdfStyles.PRIMARY);

        PiePlot<?> plot = (PiePlot<?>) chart.getPlot();

        plot.setBackgroundPaint(PdfStyles.WHITE);

        plot.setOutlineVisible(false);

        plot.setShadowPaint(null);

        // Configure status colours

        plot.setSectionPaint(
                "Passed", PdfStyles.SUCCESS
        );

        plot.setSectionPaint(
                "Failed", PdfStyles.FAILED
        );

        plot.setSectionPaint(
                "Blocked", PdfStyles.WARNING
        );

        plot.setSectionPaint(
                "Not Run", PdfStyles.NEUTRAL
        );

        // Configure chart labels

        plot.setLabelGenerator(
                new StandardPieSectionLabelGenerator(
                        "{0}: {1} ({2})",
                        new DecimalFormat(
                                "0",
                                DecimalFormatSymbols.getInstance(Locale.ROOT)
                        ),
                        new DecimalFormat(
                                "0.00%",
                                DecimalFormatSymbols.getInstance(Locale.ROOT)
                        )
                )
        );

        plot.setLabelFont(
                new Font("SansSerif", Font.PLAIN, 13)
        );

        plot.setLabelPaint(PdfStyles.TEXT);

        plot.setLabelBackgroundPaint(PdfStyles.WHITE);

        plot.setLabelOutlinePaint(null);

        plot.setLabelShadowPaint(null);

        plot.setLabelLinkPaint(PdfStyles.NEUTRAL);

        plot.setIgnoreZeroValues(true);

        plot.setNoDataMessage(
                "No test cases available for this execution"
        );

        plot.setNoDataMessageFont(
                new Font("SansSerif", Font.PLAIN, 16)
        );

        plot.setNoDataMessagePaint(
                PdfStyles.NEUTRAL
        );

        // Configure legend

        if (chart.getLegend() != null) {

            chart.getLegend().setItemFont(
                    new Font("SansSerif", Font.PLAIN, 14)
            );

            chart.getLegend().setItemPaint(
                    PdfStyles.TEXT
            );

            chart.getLegend().setBackgroundPaint(
                    PdfStyles.WHITE
            );
        }
    }
}