package pe.edu.vallegrande.losqueensagro.service.support;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import pe.edu.vallegrande.losqueensagro.model.Person;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Component
public class PersonReportExporter {

    private static final String[] EXPORT_HEADERS = {
            "NOMBRE", "APELLIDO", "DOCUMENTO", "CORREO", "ROL", "ESTADO"
    };

    public byte[] toExcel(List<Person> people) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Personas");
            writeHeader(workbook, sheet.createRow(0));
            writePeopleRows(sheet, people);
            autoSizeColumns(sheet);
            workbook.write(output);
            return output.toByteArray();
        }
    }

    public byte[] toPdf(List<Person> people) throws Exception {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            new PdfRendererBuilder()
                    .useFastMode()
                    .withHtmlContent(buildPersonReportHtml(people), null)
                    .toStream(output)
                    .run();
            return output.toByteArray();
        } catch (Exception exception) {
            log.error("No se pudo generar el PDF de personas", exception);
            throw exception;
        }
    }

    private void writeHeader(XSSFWorkbook workbook, Row header) {
        var headerStyle = workbook.createCellStyle();
        var font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        headerStyle.setFont(font);
        headerStyle.setFillForegroundColor(IndexedColors.DARK_GREEN.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        headerStyle.setAlignment(HorizontalAlignment.CENTER);
        headerStyle.setBorderBottom(BorderStyle.THIN);

        for (int column = 0; column < EXPORT_HEADERS.length; column++) {
            var cell = header.createCell(column);
            cell.setCellValue(EXPORT_HEADERS[column]);
            cell.setCellStyle(headerStyle);
        }
    }

    private void writePeopleRows(org.apache.poi.ss.usermodel.Sheet sheet, List<Person> people) {
        for (int index = 0; index < people.size(); index++) {
            Person person = people.get(index);
            Row row = sheet.createRow(index + 1);
            row.createCell(0).setCellValue(text(person.getName()));
            row.createCell(1).setCellValue(text(person.getLastName()));
            row.createCell(2).setCellValue(text(person.getDocumentType()) + " "
                    + text(person.getDocumentNumber()));
            row.createCell(3).setCellValue(text(person.getEmail()));
            row.createCell(4).setCellValue(text(person.getRole()));
            row.createCell(5).setCellValue(
                    "I".equalsIgnoreCase(person.getState()) ? "INACTIVO" : "ACTIVO");
        }
    }

    private void autoSizeColumns(org.apache.poi.ss.usermodel.Sheet sheet) {
        for (int column = 0; column < EXPORT_HEADERS.length; column++) {
            sheet.autoSizeColumn(column);
        }
    }

    private String buildPersonReportHtml(List<Person> people) throws IOException {
        String template = new ClassPathResource("template/person.html")
                .getContentAsString(StandardCharsets.UTF_8);
        StringBuilder rows = new StringBuilder();
        for (Person person : people) {
            rows.append("<tr>")
                    .append(tableCell(person.getName()))
                    .append(tableCell(person.getLastName()))
                    .append(tableCell(text(person.getDocumentType()) + " "
                            + text(person.getDocumentNumber())))
                    .append(tableCell(person.getEmail()))
                    .append(tableCell(person.getRole()))
                    .append(tableCellWithClass(
                            "I".equalsIgnoreCase(person.getState()) ? "INACTIVO" : "ACTIVO",
                            "I".equalsIgnoreCase(person.getState())
                                    ? "estado-inactivo" : "estado-activo"))
                    .append("</tr>");
        }
        return template
                .replace("{{generatedAt}}", escapeHtml(LocalDateTime.now().format(
                        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))))
                .replace("{{total}}", Integer.toString(people.size()))
                .replace("{{rows}}", rows.toString());
    }

    private String tableCell(String value) {
        return tableCellWithClass(text(value), "");
    }

    private String tableCellWithClass(String value, String cssClass) {
        return "<td" + (cssClass.isEmpty() ? "" : " class=\"" + cssClass + "\"") + ">"
                + escapeHtml(value) + "</td>";
    }

    private String escapeHtml(String value) {
        return text(value).replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String text(String value) {
        return value == null ? "" : value;
    }
}
