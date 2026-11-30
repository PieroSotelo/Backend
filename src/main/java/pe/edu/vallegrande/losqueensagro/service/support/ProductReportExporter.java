package pe.edu.vallegrande.losqueensagro.service.support;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import pe.edu.vallegrande.losqueensagro.model.Product;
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
public class ProductReportExporter {

    private static final String[] EXPORT_HEADERS = {
            "category_id", "supplier_id", "name", "description", "media_unit",
            "unit_price", "quantity", "expiration_date", "state"
    };
    private static final String GENERATED_AT_FORMAT = "dd/MM/yyyy HH:mm";
    private final HtmlReportSupport htmlReportSupport;
    private final ExcelReportSupport excelReportSupport;

    public byte[] toExcel(List<Product> products) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            writeExcelContent(workbook, products);
            return writeExcelOutput(workbook, output);
        }
    }

    private void writeExcelContent(
            XSSFWorkbook workbook,
            List<Product> products) {
        var sheet = workbook.createSheet("Productos");
        writeExcelHeader(workbook, sheet);
        writeExcelRows(sheet, products, workbook);
        excelReportSupport.resizeColumns(sheet, EXPORT_HEADERS.length);
    }

    private void writeExcelHeader(
            XSSFWorkbook workbook,
            org.apache.poi.ss.usermodel.Sheet sheet) {
        excelReportSupport.writeHeader(
                sheet,
                EXPORT_HEADERS,
                excelReportSupport.createHeaderStyle(workbook));
    }

    private void writeExcelRows(
            org.apache.poi.ss.usermodel.Sheet sheet,
            List<Product> products,
            XSSFWorkbook workbook) {
        excelReportSupport.writeRows(
                sheet,
                productRows(products),
                excelReportSupport.createBodyStyle(workbook));
    }

    private byte[] writeExcelOutput(
            XSSFWorkbook workbook,
            ByteArrayOutputStream output) throws IOException {
        workbook.write(output);
        return output.toByteArray();
    }

    public byte[] toPdf(List<Product> products) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            new com.openhtmltopdf.pdfboxout.PdfRendererBuilder()
                    .useFastMode()
                    .withHtmlContent(buildProductReportHtml(products), null)
                    .toStream(output)
                    .run();
            return output.toByteArray();
        } catch (IOException | RuntimeException exception) {
            throw new ReportGenerationException("PDF de productos", exception);
        }
    }

    private List<String[]> productRows(List<Product> products) {
        return products.stream()
                .map(this::toCsvValues)
                .toList();
    }

    private String buildProductReportHtml(List<Product> products) throws IOException {
        String template = new ClassPathResource("template/product.html")
                .getContentAsString(StandardCharsets.UTF_8);
        return template
                .replace("{{generatedAt}}", htmlReportSupport.escapeHtml(LocalDateTime.now().format(
                        DateTimeFormatter.ofPattern(GENERATED_AT_FORMAT))))
                .replace("{{total}}", Integer.toString(products.size()))
                .replace("{{rows}}", buildRows(products));
    }

    private String buildRows(List<Product> products) {
        StringBuilder rows = new StringBuilder();
        for (Product product : products) {
            rows.append(buildRow(product));
        }
        return rows.toString();
    }

    private String buildRow(Product product) {
        boolean inactive = "I".equalsIgnoreCase(product.getState());
        return "<tr>"
                .concat(htmlReportSupport.tableCell(product.getName()))
                .concat(htmlReportSupport.tableCell(product.getDescription()))
                .concat(htmlReportSupport.tableCell(product.getMediaUnit()))
                .concat(htmlReportSupport.tableCell(htmlReportSupport.text(product.getUnitPrice()), "numeric"))
                .concat(htmlReportSupport.tableCell(htmlReportSupport.text(product.getQuantity()), "numeric"))
                .concat(htmlReportSupport.tableCell(htmlReportSupport.text(product.getExpirationDate())))
                .concat(htmlReportSupport.tableCell(inactive ? "I" : "A",
                        inactive ? "estado-inactivo" : "estado-activo"))
                .concat("</tr>");
    }

    private String[] toCsvValues(Product product) {
        return new String[] {
                htmlReportSupport.text(product.getCategoryId()),
                htmlReportSupport.text(product.getSupplierId()),
                htmlReportSupport.text(product.getName()),
                htmlReportSupport.text(product.getDescription()),
                htmlReportSupport.text(product.getMediaUnit()),
                htmlReportSupport.text(product.getUnitPrice()),
                htmlReportSupport.text(product.getQuantity()),
                htmlReportSupport.text(product.getExpirationDate()),
                htmlReportSupport.text(product.getState())
        };
    }
}
