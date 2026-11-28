package pe.edu.vallegrande.losqueensagro.service.impl;

import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.*;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losqueensagro.model.Supplier;
import pe.edu.vallegrande.losqueensagro.repository.mongo.SupplierRepository;
import pe.edu.vallegrande.losqueensagro.repository.mongo.GeographicLocationRepository;
import pe.edu.vallegrande.losqueensagro.service.SupplierService;
import pe.edu.vallegrande.losqueensagro.service.support.CsvLineParser;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SupplierServiceImpl implements SupplierService {

    private final SupplierRepository supplierRepository;
    private final GeographicLocationRepository geographicLocationRepository;

    private static final String ACTIVE   = "A";
    private static final String INACTIVE = "I";

    // Encabezado CSV: snake_case igual que products.csv
    private static final String CSV_HEADER = "commercial_name,ruc,phone,email,address,ubigeo_code,state";
    private static final String CSV_HEADER_LEGACY = "commercial_name,ruc,phone,email,address,ubigeo_code";
    private static final String[] EXCEL_HEADERS = {
            "Nombre comercial", "RUC", "Telefono", "Email", "Direccion", "Ubigeo", "Estado"
    };
    private static final String[] PDF_HEADERS = EXCEL_HEADERS.clone();
    private static final float[] PDF_COLUMN_WIDTHS = {3.5f, 1.5f, 1.3f, 3f, 3.5f, 1.3f, 1f};
    private static final Color HEADER_COLOR = new Color(15, 61, 46);
    private static final Color ALTERNATE_ROW_COLOR = new Color(232, 245, 240);

    // ===========================================================================
    // CRUD existente (sin cambios)
    // ===========================================================================

    @Override
    public Flux<Supplier> findAll() {
        return supplierRepository.findAll();
    }

    @Override
    public Flux<Supplier> findByState(String state) {
        return supplierRepository.findByState(state);
    }

    @Override
    public Mono<Supplier> findById(String id) {
        return supplierRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Proveedor no encontrado")));
    }

    @Override
    public Mono<Supplier> create(Supplier supplier) {
        String geographicCode = safeTrim(supplier.getGeographicCode());

        return validateGeographicCode(geographicCode)
                .then(validateDuplicatesForCreate(supplier))
                .then(Mono.defer(() -> {
                    supplier.setGeographicCode(geographicCode);
                    if (supplier.getState() == null || supplier.getState().isBlank()) {
                        supplier.setState(ACTIVE);
                    }
                    supplier.setCreatedDate(LocalDateTime.now());
                    return supplierRepository.save(supplier);
                }));
    }

    @Override
    public Mono<Supplier> update(String id, Supplier supplier) {
        String geographicCode = safeTrim(supplier.getGeographicCode());

        return findById(id)
                .flatMap(existing -> validateGeographicCode(geographicCode)
                        .then(validateDuplicatesForUpdate(id, supplier))
                        .then(Mono.defer(() -> {
                            existing.setCommercialName(supplier.getCommercialName());
                            existing.setPhone(supplier.getPhone());
                            existing.setEmail(supplier.getEmail());
                            existing.setGeographicCode(geographicCode);
                            existing.setRuc(supplier.getRuc());
                            existing.setAddress(supplier.getAddress());
                            existing.setUpdateDate(LocalDateTime.now());
                            return supplierRepository.save(existing);
                        })));
    }

    @Override
    public Mono<Supplier> delete(String id) {
        return findById(id)
                .flatMap(existing -> {
                    existing.setState(INACTIVE);
                    existing.setDeletedDate(LocalDateTime.now());
                    return supplierRepository.save(existing);
                });
    }

    @Override
    public Mono<Supplier> restore(String id) {
        return findById(id)
                .flatMap(existing -> {
                    existing.setState(ACTIVE);
                    existing.setRestoredDate(LocalDateTime.now());
                    return supplierRepository.save(existing);
                });
    }

    // ===========================================================================
    // IMPORTACION CSV (mismo patron que ProductServiceImpl)
    // ===========================================================================

    @Override
    public Mono<Integer> importFromCsv(FilePart file) {
        if (file == null || file.filename().isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Debe seleccionar un archivo CSV"));
        }
        return file.content()
                .reduce(new StringBuilder(), (sb, buffer) -> {
                    byte[] bytes = new byte[buffer.readableByteCount()];
                    buffer.read(bytes);
                    org.springframework.core.io.buffer.DataBufferUtils.release(buffer);
                    sb.append(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
                    return sb;
                })
                .map(StringBuilder::toString)
                .flatMapMany(this::parseSuppliers)
                .concatMap(this::create)
                .count()
                .map(Math::toIntExact);
    }

    // ===========================================================================
    // EXPORTACION CSV (mismo patron que ProductServiceImpl)
    // ===========================================================================

    @Override
    public Mono<String> exportToCsv() {
        return exportToCsv("T");
    }

    @Override
    public Mono<String> exportToCsv(String state) {
        return suppliersForExport(state)
                .map(this::toCsvRow)
                .collectList()
                .map(rows -> {
                    List<String> lines = new ArrayList<>(rows.size() + 1);
                    lines.add(CSV_HEADER);
                    lines.addAll(rows);
                    return String.join("\n", lines) + "\n";
                });
    }

    // ===========================================================================
    // EXPORTACION EXCEL (POI, bloqueante en boundedElastic)
    // ===========================================================================

    @Override
    public Mono<byte[]> exportToExcel() {
        return exportToExcel("T");
    }

    @Override
    public Mono<byte[]> exportToExcel(String state) {
        return suppliersForExport(state)
                .collectList()
                .flatMap(suppliers -> Mono.fromCallable(() -> buildExcel(suppliers))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private byte[] buildExcel(List<Supplier> suppliers) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            XSSFSheet sheet = workbook.createSheet("Proveedores");
            writeExcelHeader(sheet, createHeaderStyle(workbook));
            writeSupplierRows(sheet, suppliers, createDataStyle(workbook));
            resizeExcelColumns(sheet);
            sheet.setAutoFilter(new CellRangeAddress(0, 0, 0, EXCEL_HEADERS.length - 1));
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private XSSFCellStyle createHeaderStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setColor(new XSSFColor(Color.WHITE, new DefaultIndexedColorMap()));
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(HEADER_COLOR, new DefaultIndexedColorMap()));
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

    private void writeExcelHeader(XSSFSheet sheet, XSSFCellStyle style) {
        XSSFRow row = sheet.createRow(0);
        for (int column = 0; column < EXCEL_HEADERS.length; column++) {
            XSSFCell cell = row.createCell(column);
            cell.setCellValue(EXCEL_HEADERS[column]);
            cell.setCellStyle(style);
        }
    }

    private void writeSupplierRows(
            XSSFSheet sheet,
            List<Supplier> suppliers,
            XSSFCellStyle style) {
        int rowIndex = 1;
        for (Supplier supplier : suppliers) {
            XSSFRow row = sheet.createRow(rowIndex++);
            setCell(row, 0, supplier.getCommercialName(), style);
            setCell(row, 1, supplier.getRuc(), style);
            setCell(row, 2, supplier.getPhone(), style);
            setCell(row, 3, supplier.getEmail(), style);
            setCell(row, 4, supplier.getAddress(), style);
            setCell(row, 5, supplier.getGeographicCode(), style);
            setCell(row, 6, supplier.getState(), style);
        }
    }

    private void resizeExcelColumns(XSSFSheet sheet) {
        for (int column = 0; column < EXCEL_HEADERS.length; column++) {
            sheet.autoSizeColumn(column);
            sheet.setColumnWidth(column, sheet.getColumnWidth(column) + 512);
        }
    }

    private void setCell(XSSFRow row, int col, String value, XSSFCellStyle style) {
        XSSFCell cell = row.createCell(col);
        cell.setCellValue(value != null ? value : "");
        cell.setCellStyle(style);
    }

    // ===========================================================================
    // EXPORTACION PDF (OpenPDF, bloqueante en boundedElastic)
    // ===========================================================================

    @Override
    public Mono<byte[]> exportToPdf() {
        return exportToPdf("T");
    }

    @Override
    public Mono<byte[]> exportToPdf(String state) {
        return suppliersForExport(state)
                .collectList()
                .flatMap(suppliers -> Mono.fromCallable(() -> buildPdf(suppliers))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private Flux<Supplier> suppliersForExport(String state) {
        String normalizedState = normalizeExportState(state);
        return "T".equals(normalizedState)
                ? supplierRepository.findAll()
                : supplierRepository.findByState(normalizedState);
    }

    private String normalizeExportState(String state) {
        String normalized = state == null ? "T" : state.trim().toUpperCase();
        if (!"T".equals(normalized) && !ACTIVE.equals(normalized) && !INACTIVE.equals(normalized)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El estado debe ser T (todos), A (activos) o I (inactivos)");
        }
        return normalized;
    }

    private byte[] buildPdf(List<Supplier> suppliers) throws DocumentException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4.rotate(), 36, 36, 54, 36);
        configurePdfWriter(document, output);
        document.open();
        addPdfTitle(document);
        addPdfTimestamp(document);
        document.add(buildPdfTable(suppliers));
        addPdfRecordCount(document, suppliers.size());
        document.close();
        return output.toByteArray();
    }

    private void configurePdfWriter(Document document, ByteArrayOutputStream output)
            throws DocumentException {
        PdfWriter writer = PdfWriter.getInstance(document, output);
        writer.setPageEvent(new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter currentWriter, Document currentDocument) {
                PdfContentByte content = currentWriter.getDirectContent();
                Font font = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY);
                Phrase footer = new Phrase("Pagina " + currentWriter.getPageNumber(), font);
                ColumnText.showTextAligned(content, Element.ALIGN_RIGHT, footer,
                        currentDocument.right(), currentDocument.bottom() - 20, 0);
            }
        });
    }

    private void addPdfTitle(Document document) throws DocumentException {
        Font font = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, HEADER_COLOR);
        Paragraph title = new Paragraph("Los Queens Agro S.A.C. - Reporte de Proveedores", font);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(4);
        document.add(title);
    }

    private void addPdfTimestamp(Document document) throws DocumentException {
        Font font = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
        Paragraph date = new Paragraph("Generado: " + timestamp, font);
        date.setAlignment(Element.ALIGN_CENTER);
        date.setSpacingAfter(12);
        document.add(date);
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
            cell.setBackgroundColor(HEADER_COLOR);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setPadding(5);
            table.addCell(cell);
        }
    }

    private void addPdfRows(PdfPTable table, List<Supplier> suppliers) {
        Font font = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, Color.BLACK);
        for (int index = 0; index < suppliers.size(); index++) {
            Color rowColor = index % 2 == 0 ? ALTERNATE_ROW_COLOR : Color.WHITE;
            addPdfRow(table, suppliers.get(index), rowColor, font);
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

    private void addPdfRecordCount(Document document, int count) throws DocumentException {
        Font font = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.DARK_GRAY);
        Paragraph total = new Paragraph("\nTotal de registros: " + count, font);
        total.setAlignment(Element.ALIGN_RIGHT);
        document.add(total);
    }

    // ===========================================================================
    // Helpers CSV (mismo estilo que ProductServiceImpl)
    // ===========================================================================

    private Flux<Supplier> parseSuppliers(String content) {
        List<String> lines = content.lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();

        if (lines.isEmpty()) {
            return Flux.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El archivo CSV esta vacio"));
        }

        String header = lines.getFirst();
        if (!CSV_HEADER.equalsIgnoreCase(header) && !CSV_HEADER_LEGACY.equalsIgnoreCase(header)) {
            return Flux.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El encabezado debe ser: " + CSV_HEADER));
        }

        return Flux.fromIterable(lines.subList(1, lines.size()))
                .index()
                .map(entry -> parseSupplier(
                        entry.getT1().intValue() + 2, entry.getT2()));
    }

    private Supplier parseSupplier(int lineNumber, String line) {
        List<String> values = CsvLineParser.parseLine(line);
        if (values.size() != 6 && values.size() != 7) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La linea " + lineNumber + " debe contener 6 o 7 columnas");
        }

        String state = (values.size() == 7 && !values.get(6).isBlank())
                ? values.get(6).trim().toUpperCase()
                : ACTIVE;

        try {
            return Supplier.builder()
                    .commercialName(required(values.get(0), "commercial_name", lineNumber))
                    .ruc(required(values.get(1), "ruc", lineNumber))
                    .phone(required(values.get(2), "phone", lineNumber))
                    .email(required(values.get(3), "email", lineNumber))
                    .address(required(values.get(4), "address", lineNumber))
                    .geographicCode(required(values.get(5), "ubigeo_code", lineNumber))
                    .state(state)
                    .build();
        } catch (ResponseStatusException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datos invalidos en la linea " + lineNumber, e);
        }
    }

    private String required(String value, String field, int lineNumber) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El campo " + field + " es obligatorio en la linea " + lineNumber);
        }
        return value;
    }

    private String toCsvRow(Supplier s) {
        return String.join(",",
                csvValue(s.getCommercialName()),
                csvValue(s.getRuc()),
                csvValue(s.getPhone()),
                csvValue(s.getEmail()),
                csvValue(s.getAddress()),
                csvValue(s.getGeographicCode()),
                csvValue(s.getState()));
    }

    private String csvValue(Object value) {
        if (value == null) return "";
        String text = value.toString();
        if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    // ===========================================================================
    // Helpers validacion (existentes, sin cambios)
    // ===========================================================================

    private Mono<Void> validateDuplicatesForCreate(Supplier supplier) {
        return checkDuplicate(
                supplierRepository.existsByCommercialName(supplier.getCommercialName()),
                "Ya existe un proveedor registrado con el Nombre Comercial ingresado")
                .then(checkDuplicate(
                        supplierRepository.existsByRuc(supplier.getRuc()),
                        "Ya existe un proveedor registrado con el RUC ingresado"))
                .then(checkDuplicate(
                        supplierRepository.existsByPhone(supplier.getPhone()),
                        "Ya existe un proveedor registrado con el Telefono ingresado"))
                .then(checkDuplicate(
                        supplierRepository.existsByEmail(supplier.getEmail()),
                        "Ya existe un proveedor registrado con el Correo ingresado"));
    }

    private Mono<Void> validateDuplicatesForUpdate(String id, Supplier supplier) {
        return checkDuplicate(
                supplierRepository.existsByCommercialNameAndIdNot(
                        supplier.getCommercialName(), id),
                "Ya existe otro proveedor registrado con el Nombre Comercial ingresado")
                .then(checkDuplicate(
                        supplierRepository.existsByRucAndIdNot(supplier.getRuc(), id),
                        "Ya existe otro proveedor registrado con el RUC ingresado"))
                .then(checkDuplicate(
                        supplierRepository.existsByPhoneAndIdNot(supplier.getPhone(), id),
                        "Ya existe otro proveedor registrado con el Telefono ingresado"))
                .then(checkDuplicate(
                        supplierRepository.existsByEmailAndIdNot(supplier.getEmail(), id),
                        "Ya existe otro proveedor registrado con el Correo ingresado"));
    }

    private Mono<Void> checkDuplicate(Mono<Boolean> existsMono, String errorMessage) {
        return existsMono.flatMap(exists -> {
            if (Boolean.TRUE.equals(exists)) {
                return Mono.error(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, errorMessage));
            }
            return Mono.empty();
        });
    }

    private Mono<Void> validateGeographicCode(String geographicCode) {
        if (geographicCode == null || geographicCode.isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El codigo de ubigeo es obligatorio"));
        }
        return geographicLocationRepository.findByCode(geographicCode)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "El codigo de ubigeo no existe")))
                .then();
    }

    private String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}