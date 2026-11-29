package pe.edu.vallegrande.losqueensagro.service.support;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import pe.edu.vallegrande.losqueensagro.model.Product;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
public class ProductReportExporter {

    private static final String[] EXPORT_HEADERS = {
            "category_id", "supplier_id", "name", "description", "media_unit",
            "unit_price", "quantity", "expiration_date", "state"
    };
    private static final String GENERATED_AT_FORMAT = "dd/MM/yyyy HH:mm";

    public byte[] toExcel(List<Product> products) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Productos");
            writeExcelHeader(sheet);
            writeExcelRows(sheet, products);
            autoSizeExcelColumns(sheet);
            workbook.write(output);
            return output.toByteArray();
        }
    }

    public byte[] toPdf(List<Product> products) throws Exception {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            new com.openhtmltopdf.pdfboxout.PdfRendererBuilder()
                    .useFastMode()
                    .withHtmlContent(buildProductReportHtml(products), null)
                    .toStream(output)
                    .run();
            return output.toByteArray();
        }
    }

    private void writeExcelHeader(org.apache.poi.ss.usermodel.Sheet sheet) {
        Row header = sheet.createRow(0);
        for (int column = 0; column < EXPORT_HEADERS.length; column++) {
            header.createCell(column).setCellValue(EXPORT_HEADERS[column]);
        }
    }

    private void writeExcelRows(org.apache.poi.ss.usermodel.Sheet sheet, List<Product> products) {
        for (int rowIndex = 0; rowIndex < products.size(); rowIndex++) {
            Row row = sheet.createRow(rowIndex + 1);
            String[] values = toCsvValues(products.get(rowIndex));
            for (int columnIndex = 0; columnIndex < values.length; columnIndex++) {
                row.createCell(columnIndex).setCellValue(values[columnIndex]);
            }
        }
    }

    private void autoSizeExcelColumns(org.apache.poi.ss.usermodel.Sheet sheet) {
        for (int column = 0; column < EXPORT_HEADERS.length; column++) {
            sheet.autoSizeColumn(column);
        }
    }

    private String buildProductReportHtml(List<Product> products) throws IOException {
        String template = new ClassPathResource("template/product.html")
                .getContentAsString(StandardCharsets.UTF_8);
        return template
                .replace("{{generatedAt}}", escapeHtml(LocalDateTime.now().format(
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
                .concat(tableCell(product.getName()))
                .concat(tableCell(product.getDescription()))
                .concat(tableCell(product.getMediaUnit()))
                .concat(tableCell(text(product.getUnitPrice()), "numeric"))
                .concat(tableCell(text(product.getQuantity()), "numeric"))
                .concat(tableCell(text(product.getExpirationDate())))
                .concat(tableCell(inactive ? "I" : "A",
                        inactive ? "estado-inactivo" : "estado-activo"))
                .concat("</tr>");
    }

    private String tableCell(String value) {
        return tableCell(value, "");
    }

    private String tableCell(String value, String cssClass) {
        String classAttribute = cssClass.isBlank() ? "" : " class=\"" + cssClass + "\"";
        return "<td" + classAttribute + ">" + escapeHtml(value) + "</td>";
    }

    private String[] toCsvValues(Product product) {
        return new String[] {
                text(product.getCategoryId()), text(product.getSupplierId()), text(product.getName()),
                text(product.getDescription()), text(product.getMediaUnit()), text(product.getUnitPrice()),
                text(product.getQuantity()), text(product.getExpirationDate()), text(product.getState())
        };
    }

    private String escapeHtml(String text) {
        return text(text).replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String text(Object value) {
        return value == null ? "" : value.toString();
    }
}
