package pe.edu.vallegrande.losqueensagro.service.support;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import pe.edu.vallegrande.losqueensagro.model.Person;
import pe.edu.vallegrande.losqueensagro.service.exception.ReportGenerationException;
import lombok.RequiredArgsConstructor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
@RequiredArgsConstructor
public class PersonReportExporter {

    private static final String[] EXPORT_HEADERS = {
            "NOMBRE", "APELLIDO", "DOCUMENTO", "CORREO", "ROL", "ESTADO"
    };
    private static final String GENERATED_AT_FORMAT = "dd/MM/yyyy HH:mm";
    private static final String INACTIVE_STATE = "I";
    private static final int NAME_COLUMN = 0;
    private static final int LAST_NAME_COLUMN = 1;
    private static final int DOCUMENT_COLUMN = 2;
    private static final int EMAIL_COLUMN = 3;
    private static final int ROLE_COLUMN = 4;
    private static final int STATE_COLUMN = 5;

    private final HtmlReportSupport htmlReportSupport;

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

    public byte[] toPdf(List<Person> people) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            new PdfRendererBuilder()
                    .useFastMode()
                    .withHtmlContent(buildPersonReportHtml(people), null)
                    .toStream(output)
                    .run();
            return output.toByteArray();
        } catch (IOException | RuntimeException exception) {
            throw new ReportGenerationException("PDF de personas", exception);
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
            row.createCell(NAME_COLUMN).setCellValue(htmlReportSupport.text(person.getName()));
            row.createCell(LAST_NAME_COLUMN).setCellValue(htmlReportSupport.text(person.getLastName()));
            row.createCell(DOCUMENT_COLUMN).setCellValue(htmlReportSupport.text(person.getDocumentType()) + " "
                    + htmlReportSupport.text(person.getDocumentNumber()));
            row.createCell(EMAIL_COLUMN).setCellValue(htmlReportSupport.text(person.getEmail()));
            row.createCell(ROLE_COLUMN).setCellValue(htmlReportSupport.text(person.getRole()));
            row.createCell(STATE_COLUMN).setCellValue(
                    INACTIVE_STATE.equalsIgnoreCase(person.getState()) ? "INACTIVO" : "ACTIVO");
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
                    .append(htmlReportSupport.tableCell(person.getName()))
                    .append(htmlReportSupport.tableCell(person.getLastName()))
                    .append(htmlReportSupport.tableCell(
                            htmlReportSupport.text(person.getDocumentType()) + " "
                            + htmlReportSupport.text(person.getDocumentNumber())))
                    .append(htmlReportSupport.tableCell(person.getEmail()))
                    .append(htmlReportSupport.tableCell(person.getRole()))
                    .append(htmlReportSupport.tableCell(
                            INACTIVE_STATE.equalsIgnoreCase(person.getState()) ? "INACTIVO" : "ACTIVO",
                            INACTIVE_STATE.equalsIgnoreCase(person.getState())
                                    ? "estado-inactivo" : "estado-activo"))
                    .append("</tr>");
        }
        return template
                .replace("{{generatedAt}}", htmlReportSupport.escapeHtml(LocalDateTime.now().format(
                        DateTimeFormatter.ofPattern(GENERATED_AT_FORMAT))))
                .replace("{{total}}", Integer.toString(people.size()))
                .replace("{{rows}}", rows.toString());
    }
}
