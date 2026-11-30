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
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import pe.edu.vallegrande.losqueensagro.model.GeographicLocation;
import pe.edu.vallegrande.losqueensagro.repository.mongo.GeographicLocationRepository;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class GeographicLocationReportExporter {

    private static final String CSV_HEADER = "code,region,province,district,state";
    private static final String[] EXCEL_HEADERS =
            {"Código", "Región", "Provincia", "Distrito", "Estado"};
    private static final String[] PDF_HEADERS =
            {"Código", "Región", "Provincia", "Distrito", "Estado"};
    private static final int FIRST_ROW = 0;
    private static final int FIRST_COLUMN = 0;
    private static final int FIRST_DATA_ROW_INDEX = 1;
    private static final int COLUMN_WIDTH_ADJUSTMENT = 512;
    private static final int CODE_COLUMN = 0;
    private static final int REGION_COLUMN = 1;
    private static final int PROVINCE_COLUMN = 2;
    private static final int DISTRICT_COLUMN = 3;
    private static final int STATE_COLUMN = 4;
    private static final int PDF_HEADER_FONT_SIZE = 8;
    private static final int PDF_BODY_FONT_SIZE = 8;
    private static final int PDF_CELL_PADDING = 5;
    private static final float[] PDF_COLUMN_WIDTHS = {2f, 3f, 3f, 3.5f, 1.2f};
    private static final Color BRAND_COLOR = new Color(15, 61, 46);
    private static final Color ALTERNATE_ROW_COLOR = new Color(232, 245, 240);

    private final GeographicLocationRepository geographicLocationRepository;
    private final PdfReportSupport pdfReportSupport;

    public Mono<String> exportToCsv() {
        return geographicLocationRepository.findAll()
                .map(this::toCsvRow)
                .collectList()
                .map(rows -> assembleCsv(rows));
    }

    private String assembleCsv(List<String> rows) {
        return CsvValueFormatter.buildCsv(CSV_HEADER, rows);
    }

    private String toCsvRow(GeographicLocation location) {
        return String.join(",",
                CsvValueFormatter.format(location.getCode()),
                CsvValueFormatter.format(location.getRegion()),
                CsvValueFormatter.format(location.getProvince()),
                CsvValueFormatter.format(location.getDistrict()),
                CsvValueFormatter.format(location.getState()));
    }

    public Mono<byte[]> exportToExcel() {
        return geographicLocationRepository.findAll()
                .collectList()
                .flatMap(locations -> Mono.fromCallable(() -> buildExcel(locations))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private byte[] buildExcel(List<GeographicLocation> locations) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = prepareExcelSheet(workbook);
            XSSFCellStyle headerStyle = createHeaderStyle(workbook);
            XSSFCellStyle bodyStyle = createBodyStyle(workbook);
            writeHeader(sheet, headerStyle);
            writeRows(sheet, locations, bodyStyle);
            resizeColumns(sheet);
            return writeWorkbook(workbook, output);
        }
    }

    private Sheet prepareExcelSheet(XSSFWorkbook workbook) {
        return workbook.createSheet("Ubigeos");
    }

    private byte[] writeWorkbook(
            XSSFWorkbook workbook,
            ByteArrayOutputStream output) throws IOException {
        workbook.write(output);
        return output.toByteArray();
    }

    private XSSFCellStyle createHeaderStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        var font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.DARK_GREEN.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.THIN);
        return style;
    }

    private XSSFCellStyle createBodyStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        style.setBorderBottom(BorderStyle.HAIR);
        style.setBorderRight(BorderStyle.HAIR);
        return style;
    }

    private void writeHeader(Sheet sheet, XSSFCellStyle style) {
        Row row = sheet.createRow(FIRST_ROW);
        for (int columnIndex = FIRST_COLUMN;
             columnIndex < EXCEL_HEADERS.length;
             columnIndex++) {
            var cell = row.createCell(columnIndex);
            cell.setCellValue(EXCEL_HEADERS[columnIndex]);
            cell.setCellStyle(style);
        }
        sheet.setAutoFilter(new CellRangeAddress(
                FIRST_ROW, FIRST_ROW, FIRST_COLUMN, EXCEL_HEADERS.length - 1));
    }

    private void writeRows(
            Sheet sheet,
            List<GeographicLocation> locations,
            XSSFCellStyle style) {
        int rowIndex = FIRST_DATA_ROW_INDEX;
        for (GeographicLocation location : locations) {
            Row row = sheet.createRow(rowIndex++);
            writeCell(row, CODE_COLUMN, location.getCode(), style);
            writeCell(row, REGION_COLUMN, location.getRegion(), style);
            writeCell(row, PROVINCE_COLUMN, location.getProvince(), style);
            writeCell(row, DISTRICT_COLUMN, location.getDistrict(), style);
            writeCell(row, STATE_COLUMN, location.getState(), style);
        }
    }

    private void writeCell(
            Row row,
            int columnIndex,
            String value,
            XSSFCellStyle style) {
        var cell = row.createCell(columnIndex);
        cell.setCellValue(value == null ? "" : value);
        cell.setCellStyle(style);
    }

    private void resizeColumns(Sheet sheet) {
        for (int columnIndex = FIRST_COLUMN;
             columnIndex < EXCEL_HEADERS.length;
             columnIndex++) {
            sheet.autoSizeColumn(columnIndex);
            sheet.setColumnWidth(
                    columnIndex,
                    sheet.getColumnWidth(columnIndex) + COLUMN_WIDTH_ADJUSTMENT);
        }
    }

    public Mono<byte[]> exportToPdf() {
        return geographicLocationRepository.findAll()
                .collectList()
                .flatMap(locations -> Mono.fromCallable(() -> buildPdf(locations))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private byte[] buildPdf(List<GeographicLocation> locations) throws DocumentException {
        return pdfReportSupport.render(
                "Los Queens Agro S.A.C. - Reporte de Ubigeos",
                locations.size(),
                () -> buildPdfTable(locations));
    }

    private PdfPTable buildPdfTable(List<GeographicLocation> locations)
            throws DocumentException {
        PdfPTable table = new PdfPTable(PDF_HEADERS.length);
        table.setWidthPercentage(100);
        // Unequal widths give names and districts more room and reserve less for code/state.
        table.setWidths(PDF_COLUMN_WIDTHS);
        table.setHeaderRows(1);
        addPdfHeader(table);
        addPdfRows(table, locations);
        return table;
    }

    private void addPdfHeader(PdfPTable table) {
        Font font = FontFactory.getFont(
                FontFactory.HELVETICA_BOLD,
                PDF_HEADER_FONT_SIZE,
                Color.WHITE);
        for (String header : PDF_HEADERS) {
            PdfPCell cell = new PdfPCell(new Phrase(header, font));
            cell.setBackgroundColor(BRAND_COLOR);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setPadding(PDF_CELL_PADDING);
            table.addCell(cell);
        }
    }

    private void addPdfRows(
            PdfPTable table,
            List<GeographicLocation> locations) {
        Font font = FontFactory.getFont(
                FontFactory.HELVETICA,
                PDF_BODY_FONT_SIZE,
                Color.BLACK);
        for (int index = 0; index < locations.size(); index++) {
            // Alternating tones improve horizontal readability across each row.
            Color rowColor = index % 2 == 0
                    ? ALTERNATE_ROW_COLOR
                    : Color.WHITE;
            addPdfRow(table, locations.get(index), rowColor, font);
        }
    }

    private void addPdfRow(
            PdfPTable table,
            GeographicLocation location,
            Color rowColor,
            Font font) {
        String[] values = {
                location.getCode(),
                location.getRegion(),
                location.getProvince(),
                location.getDistrict(),
                location.getState()
        };
        for (String value : values) {
            PdfPCell cell = new PdfPCell(
                    new Phrase(value == null ? "" : value, font));
            cell.setBackgroundColor(rowColor);
            cell.setPadding(PDF_CELL_PADDING);
            table.addCell(cell);
        }
    }
}
