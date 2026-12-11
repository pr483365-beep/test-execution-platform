package com.ramya.shop.reportingservice.service.pdf;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;

public class PdfHeaderFooterEvent extends PdfPageEventHelper {

    private final Long executionId;

    public PdfHeaderFooterEvent(Long executionId) {

        this.executionId = executionId;
    }

    @Override
    public void onEndPage(
            PdfWriter writer,
            Document document) {

        PdfContentByte canvas =
                writer.getDirectContent();

        addHeader(canvas, document);

        addFooter(canvas, document, writer);
    }

    private void addHeader(
            PdfContentByte canvas,
            Document document) {

        float headerY = document.top() + 20f;

        ColumnText.showTextAligned(
                canvas,
                Element.ALIGN_LEFT,
                new Phrase(
                        "TEST EXECUTION PLATFORM",
                        PdfStyles.boldFont()
                ),
                document.left(),
                headerY,
                0
        );

        ColumnText.showTextAligned(
                canvas,
                Element.ALIGN_RIGHT,
                new Phrase(
                        "Execution #" + executionId,
                        PdfStyles.smallFont()
                ),
                document.right(),
                headerY,
                0
        );

        drawHorizontalLine(
                canvas,
                document.left(),
                document.right(),
                headerY - 8f
        );
    }

    private void addFooter(
            PdfContentByte canvas,
            Document document,
            PdfWriter writer) {

        float footerY = document.bottom() - 20f;

        drawHorizontalLine(
                canvas,
                document.left(),
                document.right(),
                footerY + 12f
        );

        ColumnText.showTextAligned(
                canvas,
                Element.ALIGN_LEFT,
                new Phrase(
                        "Test Execution & Automation Platform",
                        PdfStyles.smallFont()
                ),
                document.left(),
                footerY,
                0
        );

        ColumnText.showTextAligned(
                canvas,
                Element.ALIGN_RIGHT,
                new Phrase(
                        "Page " + writer.getPageNumber(),
                        PdfStyles.smallFont()
                ),
                document.right(),
                footerY,
                0
        );
    }

    private void drawHorizontalLine(
            PdfContentByte canvas,
            float startX,
            float endX,
            float y) {

        canvas.saveState();

        try {

            canvas.setColorStroke(PdfStyles.BORDER);

            canvas.setLineWidth(0.7f);

            canvas.moveTo(startX, y);

            canvas.lineTo(endX, y);

            canvas.stroke();

        } finally {

            canvas.restoreState();
        }
    }
}