package pe.edu.vallegrande.losqueensagro.service.support;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ExcelReportSupport {

    private static final int HEADER_ROW = 0;
    private static final int FIRST_DATA_ROW = 1;
    private static final int COLUMN_WIDTH_ADJUSTMENT = 512;

    public XSSFCellStyle createHeaderStyle(XSSFWorkbook workbook) {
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

    public XSSFCellStyle createBodyStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        style.setBorderBottom(BorderStyle.HAIR);
        style.setBorderRight(BorderStyle.HAIR);
        return style;
    }

    public void writeHeader(
            Sheet sheet,
            String[] headers,
            XSSFCellStyle headerStyle) {
        Row row = sheet.createRow(HEADER_ROW);
        for (int column = 0; column < headers.length; column++) {
            var cell = row.createCell(column);
            cell.setCellValue(headers[column]);
            cell.setCellStyle(headerStyle);
        }
    }

    public void writeRows(
            Sheet sheet,
            List<String[]> rows,
            XSSFCellStyle bodyStyle) {
        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            writeRow(sheet, rowIndex + FIRST_DATA_ROW, rows.get(rowIndex), bodyStyle);
        }
    }

    private void writeRow(
            Sheet sheet,
            int rowIndex,
            String[] values,
            XSSFCellStyle bodyStyle) {
        Row row = sheet.createRow(rowIndex);
        for (int column = 0; column < values.length; column++) {
            var cell = row.createCell(column);
            cell.setCellValue(values[column]);
            cell.setCellStyle(bodyStyle);
        }
    }

    public void resizeColumns(Sheet sheet, int columnCount) {
        for (int column = 0; column < columnCount; column++) {
            sheet.autoSizeColumn(column);
            sheet.setColumnWidth(
                    column,
                    sheet.getColumnWidth(column) + COLUMN_WIDTH_ADJUSTMENT);
        }
    }
}
