package pe.edu.vallegrande.losQueensAgro.service.impl;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losQueensAgro.model.Product;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.CategoryRepository;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.ProductRepository;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.SupplierRepository;
import pe.edu.vallegrande.losQueensAgro.service.ProductService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@Service
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;

    public ProductServiceImpl(ProductRepository productRepository,
                              CategoryRepository categoryRepository,
                              SupplierRepository supplierRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
    }

    private static final String ACTIVE = "A";
    private static final String INACTIVE = "I";
    private static final int MIN_IMPORT_RECORDS = 10;
    private static final String CSV_HEADER = "category_id,supplier_id,name,description,media_unit,unit_price,quantity,expiration_date,state";

    @Override
    public Flux<Product> findAll() {
        return productRepository.findAll();
    }

    @Override
    public Flux<Product> findByState(String state) {
        return productRepository.findByState(state);
    }

    @Override
    public Mono<Product> findById(String id) {
        return productRepository.findById(id);
    }

    @Override
    public Mono<Product> create(Product product) {
        return validateReferences(product)
                .then(Mono.defer(() -> {
                    product.setState(ACTIVE);
                    product.setCreatedDate(LocalDateTime.now());
                    return productRepository.save(product);
                }));
    }

    @Override
    public Mono<Product> update(String id, Product product) {
        return productRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Producto no encontrado")))
                .flatMap(existing -> validateReferences(product)
                        .then(Mono.defer(() -> {
                            existing.setCategoryId(product.getCategoryId());
                            existing.setSupplierId(product.getSupplierId());
                            existing.setName(product.getName());
                            existing.setDescription(product.getDescription());
                            existing.setMediaUnit(product.getMediaUnit());
                            existing.setUnitPrice(product.getUnitPrice());
                            existing.setQuantity(product.getQuantity());
                            existing.setExpirationDate(product.getExpirationDate());
                            existing.setUpdateDate(LocalDateTime.now());
                            return productRepository.save(existing);
                        })));
    }

    @Override
    public Mono<Product> delete(String id) {
        return productRepository.findById(id)
                .flatMap(existing -> {
                    existing.setState(INACTIVE);
                    existing.setDeletedDate(LocalDateTime.now());
                    return productRepository.save(existing);
                });
    }

    @Override
    public Mono<Product> restore(String id) {
        return productRepository.findById(id)
                .flatMap(existing -> {
                    existing.setState(ACTIVE);
                    existing.setRestoredDate(LocalDateTime.now());
                    return productRepository.save(existing);
                });
    }

    @Override
    public Mono<Integer> importFromCsv(org.springframework.http.codec.multipart.FilePart file) {
        if (file == null || file.filename().isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Debe seleccionar un archivo CSV"));
        }
        return file.content()
                .reduce(new StringBuilder(), (content, buffer) -> {
                    byte[] bytes = new byte[buffer.readableByteCount()];
                    buffer.read(bytes);
                    org.springframework.core.io.buffer.DataBufferUtils.release(buffer);
                    content.append(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
                    return content;
                })
                .map(StringBuilder::toString)
                .flatMapMany(this::parseProducts)
                .concatMap(this::create)
                .count()
                .map(Math::toIntExact);
    }

    @Override
    public Mono<String> exportToCsv() {
        return exportToCsv("T");
    }

    @Override
    public Mono<String> exportToCsv(String state) {
        return productsForExport(state)
                .map(this::toCsvRow)
                .collectList()
                .map(rows -> {
                    List<String> lines = new ArrayList<>(rows.size() + 1);
                    lines.add(CSV_HEADER);
                    lines.addAll(rows);
                    return String.join("\n", lines) + "\n";
                });
    }

    @Override
    public Mono<byte[]> exportToExcel(String state) {
        return productsForExport(state)
                .collectList()
                .flatMap(products -> Mono.fromCallable(() -> buildExcel(products))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    @Override
    public Mono<byte[]> exportToPdf(String state) {
        return productsForExport(state)
                .collectList()
                .flatMap(products -> Mono.fromCallable(() -> buildPdf(products))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private Flux<Product> productsForExport(String state) {
        String normalizedState = normalizeExportState(state);
        return "T".equals(normalizedState)
                ? productRepository.findAll()
                : productRepository.findByState(normalizedState);
    }

    private String normalizeExportState(String state) {
        String normalized = state == null ? "T" : state.trim().toUpperCase();
        if (!"T".equals(normalized) && !ACTIVE.equals(normalized) && !INACTIVE.equals(normalized)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El estado debe ser T (todos), A (activos) o I (inactivos)");
        }
        return normalized;
    }

    private byte[] buildExcel(List<Product> products) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Productos");
            var header = sheet.createRow(0);
            String[] columns = CSV_HEADER.split(",");
            for (int index = 0; index < columns.length; index++) {
                header.createCell(index).setCellValue(columns[index]);
            }
            for (int rowIndex = 0; rowIndex < products.size(); rowIndex++) {
                Product product = products.get(rowIndex);
                Row row = sheet.createRow(rowIndex + 1);
                String[] values = toCsvValues(product);
                for (int columnIndex = 0; columnIndex < values.length; columnIndex++) {
                    row.createCell(columnIndex).setCellValue(values[columnIndex]);
                }
            }
            for (int index = 0; index < columns.length; index++) {
                sheet.autoSizeColumn(index);
            }
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private byte[] buildPdf(List<Product> products) throws Exception {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            String html = buildProductReportHtml(products);
            new com.openhtmltopdf.pdfboxout.PdfRendererBuilder()
                    .useFastMode()
                    .withHtmlContent(html, null)
                    .toStream(output)
                    .run();
            return output.toByteArray();
        }
    }

    private String buildProductReportHtml(List<Product> products) throws IOException {
        String template = new ClassPathResource("template/product.html")
                .getContentAsString(StandardCharsets.UTF_8);
        StringBuilder rows = new StringBuilder();
        for (Product product : products) {
            boolean inactive = INACTIVE.equalsIgnoreCase(product.getState());
            rows.append("<tr>")
                    .append("<td>").append(escapeHtml(value(product.getName()))).append("</td>")
                    .append("<td>").append(escapeHtml(value(product.getDescription()))).append("</td>")
                    .append("<td>").append(escapeHtml(value(product.getMediaUnit()))).append("</td>")
                    .append("<td class=\"numeric\">").append(escapeHtml(value(product.getUnitPrice()))).append("</td>")
                    .append("<td class=\"numeric\">").append(escapeHtml(value(product.getQuantity()))).append("</td>")
                    .append("<td>").append(escapeHtml(value(product.getExpirationDate()))).append("</td>")
                    .append("<td class=\"")
                    .append(inactive ? "estado-inactivo" : "estado-activo")
                    .append("\">")
                    .append(inactive ? "I" : "A")
                    .append("</td>")
                    .append("</tr>");
        }
        return template
                .replace("{{generatedAt}}", escapeHtml(LocalDateTime.now().format(
                        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))))
                .replace("{{total}}", Integer.toString(products.size()))
                .replace("{{rows}}", rows.toString());
    }

    private String escapeHtml(String text) {
        return value(text).replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String[] toCsvValues(Product product) {
        return new String[] {
                value(product.getCategoryId()), value(product.getSupplierId()), value(product.getName()),
                value(product.getDescription()), value(product.getMediaUnit()), value(product.getUnitPrice()),
                value(product.getQuantity()), value(product.getExpirationDate()), value(product.getState())
        };
    }

    private String value(Object value) {
        return value == null ? "" : value.toString();
    }

    private Mono<Void> validateReferences(Product product) {
        return validateReference(
                product.getCategoryId(),
                () -> categoryRepository.existsById(product.getCategoryId()),
                "La categoría indicada no existe")
                .then(validateReference(
                        product.getSupplierId(),
                        () -> supplierRepository.existsById(product.getSupplierId()),
                        "El proveedor indicado no existe"));
    }

    private Mono<Void> validateReference(String id, Supplier<Mono<Boolean>> existsCheck, String message) {
        if (id == null || id.isBlank()) {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, message));
        }
        return existsCheck.get().flatMap(found -> Boolean.TRUE.equals(found)
                ? Mono.empty()
                : Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, message)));
    }

    private Flux<Product> parseProducts(String content) {
        List<String> lines = content.lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();

        if (lines.isEmpty()) {
            return Flux.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El archivo CSV está vacío"));
        }

        String header = lines.getFirst();
        if (!CSV_HEADER.equalsIgnoreCase(header)) {
            return Flux.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El encabezado debe ser: " + CSV_HEADER));
        }

        List<String> productLines = lines.subList(1, lines.size());
        if (productLines.size() < MIN_IMPORT_RECORDS) {
            return Flux.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El archivo CSV debe contener al menos " + MIN_IMPORT_RECORDS + " productos"));
        }

        return Flux.fromIterable(productLines)
                .index()
                .map(entry -> parseProduct(entry.getT1().intValue() + 2, entry.getT2()));
    }

    private Product parseProduct(int lineNumber, String line) {
        return parseProduct(lineNumber, parseCsvLine(line));
    }

    private Product parseProduct(int lineNumber, List<String> values) {
        if (values.size() != 9) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La línea " + lineNumber + " debe contener 9 columnas");
        }

        try {
            return Product.builder()
                    .categoryId(required(values.get(0), "category_id", lineNumber))
                    .supplierId(required(values.get(1), "supplier_id", lineNumber))
                    .name(required(values.get(2), "name", lineNumber))
                    .description(values.get(3))
                    .mediaUnit(values.get(4))
                    .unitPrice(parseDouble(values.get(5), "unit_price", lineNumber))
                    .quantity(parseInteger(values.get(6), "quantity", lineNumber))
                    .expirationDate(parseDate(values.get(7), "expiration_date", lineNumber))
                    .state(values.get(8).isBlank() ? ACTIVE : values.get(8))
                    .build();
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Datos inválidos en la línea " + lineNumber, exception);
        }
    }

    private List<String> parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;

        for (int index = 0; index < line.length(); index++) {
            char current = line.charAt(index);
            if (current == '"') {
                if (quoted && index + 1 < line.length() && line.charAt(index + 1) == '"') {
                    value.append('"');
                    index++;
                } else {
                    quoted = !quoted;
                }
            } else if (current == ',' && !quoted) {
                values.add(value.toString().trim());
                value.setLength(0);
            } else {
                value.append(current);
            }
        }
        if (quoted) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV con comillas sin cerrar");
        }
        values.add(value.toString().trim());
        return values;
    }

    private String required(String value, String field, int lineNumber) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El campo " + field + " es obligatorio en la línea " + lineNumber);
        }
        return value;
    }

    private Double parseDouble(String value, String field, int lineNumber) {
        try {
            return Double.valueOf(required(value, field, lineNumber));
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El campo " + field + " no es numérico en la línea " + lineNumber);
        }
    }

    private Integer parseInteger(String value, String field, int lineNumber) {
        try {
            return Integer.valueOf(required(value, field, lineNumber));
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El campo " + field + " no es entero en la línea " + lineNumber);
        }
    }

    private LocalDateTime parseDate(String value, String field, int lineNumber) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value);
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El campo " + field + " debe usar formato yyyy-MM-ddTHH:mm:ss en la línea " + lineNumber);
        }
    }

    private String toCsvRow(Product product) {
        return String.join(",",
                csvValue(product.getCategoryId()),
                csvValue(product.getSupplierId()),
                csvValue(product.getName()),
                csvValue(product.getDescription()),
                csvValue(product.getMediaUnit()),
                csvValue(product.getUnitPrice()),
                csvValue(product.getQuantity()),
                csvValue(product.getExpirationDate()),
                csvValue(product.getState()));
    }

    private String csvValue(Object value) {
        if (value == null) {
            return "";
        }
        String text = value.toString();
        if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}
