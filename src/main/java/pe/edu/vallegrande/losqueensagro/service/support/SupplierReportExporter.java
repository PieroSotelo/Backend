package pe.edu.vallegrande.losqueensagro.service.support;

import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.DefaultIndexedColorMap;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import pe.edu.vallegrande.losqueensagro.model.Supplier;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class SupplierReportExporter {

    private static final String[] EXCEL_HEADERS = {
            "Nombre comercial", "RUC", "Telefono", "Email", "Direccion", "Ubigeo", "Estado"
    };
    private static final String[] PDF_HEADERS = EXCEL_HEADERS.clone();
    private static final float[] PDF_COLUMN_WIDTHS = {3.5f, 1.5f, 1.3f, 3f, 3.5f, 1.3f, 1f};
    private static final Color BRAND_COLOR = new Color(15, 61, 46);
    private static final Color ALTERNATE_ROW_COLOR = new Color(232, 245, 240);
    private static final int COLUMN_WIDTH_ADJUSTMENT = 512;

    private final PdfReportSupport pdfReportSupport;

    public byte[] toExcel(List<Supplier> suppliers) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            XSSFSheet sheet = workbook.createSheet("Proveedores");
            writeHeader(sheet, createHeaderStyle(workbook));
            writeRows(sheet, suppliers, createDataStyle(workbook));
            resizeColumns(sheet);
            sheet.setAutoFilter(new CellRangeAddress(0, 0, 0, EXCEL_HEADERS.length - 1));
            workbook.write(output);
            return output.toByteArray();
        }
    }

    public byte[] toPdf(List<Supplier> suppliers) throws DocumentException {
        return pdfReportSupport.render(
                "Los Queens Agro S.A.C. - Reporte de Proveedores",
                suppliers.size(),
                () -> buildPdfTable(suppliers));
    }

    private XSSFCellStyle createHeaderStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setColor(new XSSFColor(Color.WHITE, new DefaultIndexedColorMap()));
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(BRAND_COLOR, new DefaultIndexedColorMap()));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.THIN);
        return style;
    }

    private XSSFCellStyle createDataStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        style.setBorderBottom(BorderStyle.HAIR);
        style.setBorderRight(BorderStyle.HAIR);
        return style;
    }

    private void writeHeader(XSSFSheet sheet, XSSFCellStyle style) {
        XSSFRow row = sheet.createRow(0);
        for (int column = 0; column < EXCEL_HEADERS.length; column++) {
            XSSFCell cell = row.createCell(column);
            cell.setCellValue(EXCEL_HEADERS[column]);
            cell.setCellStyle(style);
        }
    }

    private void writeRows(XSSFSheet sheet, List<Supplier> suppliers, XSSFCellStyle style) {
        for (int rowIndex = 0; rowIndex < suppliers.size(); rowIndex++) {
            Supplier supplier = suppliers.get(rowIndex);
            XSSFRow row = sheet.createRow(rowIndex + 1);
            setCell(row, 0, supplier.getCommercialName(), style);
            setCell(row, 1, supplier.getRuc(), style);
            setCell(row, 2, supplier.getPhone(), style);
            setCell(row, 3, supplier.getEmail(), style);
            setCell(row, 4, supplier.getAddress(), style);
            setCell(row, 5, supplier.getGeographicCode(), style);
            setCell(row, 6, supplier.getState(), style);
        }
    }

    private void resizeColumns(XSSFSheet sheet) {
        for (int column = 0; column < EXCEL_HEADERS.length; column++) {
            sheet.autoSizeColumn(column);
            sheet.setColumnWidth(column, sheet.getColumnWidth(column) + COLUMN_WIDTH_ADJUSTMENT);
        }
    }

    private void setCell(XSSFRow row, int column, String value, XSSFCellStyle style) {
        XSSFCell cell = row.createCell(column);
        cell.setCellValue(value == null ? "" : value);
        cell.setCellStyle(style);
    }

    private PdfPTable buildPdfTable(List<Supplier> suppliers) throws DocumentException {
        PdfPTable table = new PdfPTable(PDF_HEADERS.length);
        table.setWidthPercentage(100);
        table.setWidths(PDF_COLUMN_WIDTHS);
        table.setHeaderRows(1);
        addPdfHeader(table);
        addPdfRows(table, suppliers);
        return table;
    }

    private void addPdfHeader(PdfPTable table) {
        Font font = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
        for (String header : PDF_HEADERS) {
            PdfPCell cell = new PdfPCell(new Phrase(header, font));
            cell.setBackgroundColor(BRAND_COLOR);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setPadding(5);
            table.addCell(cell);
        }
    }

    private void addPdfRows(PdfPTable table, List<Supplier> suppliers) {
        Font font = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, Color.BLACK);
        for (int index = 0; index < suppliers.size(); index++) {
            addPdfRow(table, suppliers.get(index),
                    index % 2 == 0 ? ALTERNATE_ROW_COLOR : Color.WHITE, font);
        }
    }

    private void addPdfRow(PdfPTable table, Supplier supplier, Color rowColor, Font font) {
        String[] values = {
                supplier.getCommercialName(), supplier.getRuc(), supplier.getPhone(),
                supplier.getEmail(), supplier.getAddress(), supplier.getGeographicCode(),
                supplier.getState()
        };
        for (String value : values) {
            PdfPCell cell = new PdfPCell(new Phrase(value == null ? "" : value, font));
            cell.setBackgroundColor(rowColor);
            cell.setPadding(4);
            table.addCell(cell);
        }
    }
}
