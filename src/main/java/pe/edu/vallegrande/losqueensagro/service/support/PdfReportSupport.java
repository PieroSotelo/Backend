package pe.edu.vallegrande.losqueensagro.service.support;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component
public class PdfReportSupport {

    private static final float PAGE_MARGIN_LEFT = 36;
    private static final float PAGE_MARGIN_RIGHT = 36;
    private static final float PAGE_MARGIN_TOP = 54;
    private static final float PAGE_MARGIN_BOTTOM = 36;
    private static final int FOOTER_OFFSET = 20;
    private static final int TITLE_FONT_SIZE = 14;
    private static final int TIMESTAMP_FONT_SIZE = 9;
    private static final int FOOTER_FONT_SIZE = 8;
    private static final int RECORD_COUNT_FONT_SIZE = 9;
    private static final String DATE_TIME_FORMAT = "dd/MM/yyyy HH:mm:ss";
    private static final Color BRAND_COLOR = new Color(15, 61, 46);
    private static final float TITLE_SPACING_AFTER = 4;
    private static final float TIMESTAMP_SPACING_AFTER = 12;

    @FunctionalInterface
    public interface TableFactory {
        PdfPTable create() throws DocumentException;
    }

    public byte[] render(String reportTitle, int recordCount, TableFactory tableFactory)
            throws DocumentException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Document document = createDocument();
        PdfWriter writer = createWriter(document, output);
        configureFooter(writer);
        composeDocument(document, reportTitle, recordCount, tableFactory);
        return output.toByteArray();
    }

    private Document createDocument() {
        return new Document(
                PageSize.A4.rotate(),
                PAGE_MARGIN_LEFT,
                PAGE_MARGIN_RIGHT,
                PAGE_MARGIN_TOP,
                PAGE_MARGIN_BOTTOM);
    }

    private PdfWriter createWriter(
            Document document,
            ByteArrayOutputStream output) throws DocumentException {
        return PdfWriter.getInstance(document, output);
    }

    private void composeDocument(
            Document document,
            String reportTitle,
            int recordCount,
            TableFactory tableFactory) throws DocumentException {
        document.open();
        addTitle(document, reportTitle);
        addTimestamp(document);
        addTable(document, tableFactory);
        addRecordCount(document, recordCount);
        document.close();
    }

    private void addTable(
            Document document,
            TableFactory tableFactory) throws DocumentException {
        document.add(tableFactory.create());
    }

    private void configureFooter(PdfWriter writer) {
        writer.setPageEvent(new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter currentWriter, Document currentDocument) {
                PdfContentByte content = currentWriter.getDirectContent();
                Font font = FontFactory.getFont(
                        FontFactory.HELVETICA, FOOTER_FONT_SIZE, Color.GRAY);
                Phrase footer = new Phrase("Página " + currentWriter.getPageNumber(), font);
                ColumnText.showTextAligned(
                        content, Element.ALIGN_RIGHT, footer,
                        currentDocument.right(), currentDocument.bottom() - FOOTER_OFFSET, 0);
            }
        });
    }

    private void addTitle(Document document, String reportTitle) throws DocumentException {
        Font titleFont = FontFactory.getFont(
                FontFactory.HELVETICA_BOLD, TITLE_FONT_SIZE, BRAND_COLOR);
        Paragraph title = new Paragraph(reportTitle, titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(TITLE_SPACING_AFTER);
        document.add(title);
    }

    private void addTimestamp(Document document) throws DocumentException {
        Font dateFont = FontFactory.getFont(
                FontFactory.HELVETICA, TIMESTAMP_FONT_SIZE, Color.DARK_GRAY);
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern(DATE_TIME_FORMAT));
        Paragraph date = new Paragraph("Generado: " + timestamp, dateFont);
        date.setAlignment(Element.ALIGN_CENTER);
        date.setSpacingAfter(TIMESTAMP_SPACING_AFTER);
        document.add(date);
    }

    private void addRecordCount(Document document, int recordCount) throws DocumentException {
        Font font = FontFactory.getFont(
                FontFactory.HELVETICA_BOLD, RECORD_COUNT_FONT_SIZE, Color.DARK_GRAY);
        Paragraph total = new Paragraph(
                Chunk.NEWLINE + "Total de registros: " + recordCount, font);
        total.setAlignment(Element.ALIGN_RIGHT);
        document.add(total);
    }
}
