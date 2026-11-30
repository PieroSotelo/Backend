package pe.edu.vallegrande.losqueensagro.service.support;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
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

    private final HtmlReportSupport htmlReportSupport;
    private final ExcelReportSupport excelReportSupport;

    public byte[] toExcel(List<Person> people) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Personas");
            excelReportSupport.writeHeader(
                    sheet,
                    EXPORT_HEADERS,
                    excelReportSupport.createHeaderStyle(workbook));
            excelReportSupport.writeRows(
                    sheet,
                    personRows(people),
                    excelReportSupport.createBodyStyle(workbook));
            excelReportSupport.resizeColumns(sheet, EXPORT_HEADERS.length);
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

    private List<String[]> personRows(List<Person> people) {
        return people.stream()
                .map(this::personRow)
                .toList();
    }

    private String[] personRow(Person person) {
        return new String[] {
                htmlReportSupport.text(person.getName()),
                htmlReportSupport.text(person.getLastName()),
                htmlReportSupport.text(person.getDocumentType()) + " "
                        + htmlReportSupport.text(person.getDocumentNumber()),
                htmlReportSupport.text(person.getEmail()),
                htmlReportSupport.text(person.getRole()),
                INACTIVE_STATE.equalsIgnoreCase(person.getState())
                        ? "INACTIVO"
                        : "ACTIVO"
        };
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
