package com.ramya.shop.reportingservice.service.pdf;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Image;
import com.lowagie.text.Paragraph;

import com.ramya.shop.reportingservice.exception.ReportGenerationException;
import com.ramya.shop.reportingservice.service.pdf.model.ExecutionSummary;

import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class PdfChartSection {

    private final PdfChartService pdfChartService;

    public PdfChartSection(
            PdfChartService pdfChartService) {

        this.pdfChartService = pdfChartService;
    }

    public void addSection(
            Document document,
            ExecutionSummary summary)
            throws DocumentException {

        byte[] chartBytes =
                pdfChartService.generateExecutionPieChart(summary);

        try {

            Image chartImage = Image.getInstance(chartBytes);

            chartImage.scaleToFit(500f, 320f);

            chartImage.setAlignment(Element.ALIGN_CENTER);

            chartImage.setSpacingBefore(10f);

            chartImage.setSpacingAfter(15f);

            Paragraph heading = new Paragraph(
                    "3. Execution Statistics",
                    PdfStyles.sectionHeadingFont()
            );

            heading.setKeepTogether(true);

            document.add(heading);

            document.add(chartImage);

        } catch (IOException exception) {

            throw new ReportGenerationException(
                    "Unable to embed execution chart into PDF",
                    exception
            );
        }
    }
}