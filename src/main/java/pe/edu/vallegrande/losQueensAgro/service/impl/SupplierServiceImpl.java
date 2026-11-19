package pe.edu.vallegrande.losQueensAgro.service.impl;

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
import pe.edu.vallegrande.losQueensAgro.model.Supplier;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.SupplierRepository;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.UbigeoRepository;
import pe.edu.vallegrande.losQueensAgro.service.SupplierService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SupplierServiceImpl implements SupplierService {

    private final SupplierRepository supplierRepository;
    private final UbigeoRepository ubigeoRepository;

    private static final String ACTIVE   = "A";
    private static final String INACTIVE = "I";

    // Encabezado CSV: snake_case igual que products.csv
    private static final String CSV_HEADER = "commercial_name,ruc,phone,email,address,ubigeo_code,state";
    private static final String CSV_HEADER_LEGACY = "commercial_name,ruc,phone,email,address,ubigeo_code";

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
        String ubigeoCode = safeTrim(supplier.getUbigeoCode());

        return validateUbigeoCode(ubigeoCode)
                .then(validateDuplicatesForCreate(supplier))
                .then(Mono.defer(() -> {
                    supplier.setUbigeoCode(ubigeoCode);
                    if (supplier.getState() == null || supplier.getState().isBlank()) {
                        supplier.setState(ACTIVE);
                    }
                    supplier.setCreatedDate(LocalDateTime.now());
                    return supplierRepository.save(supplier);
                }));
    }

    @Override
    public Mono<Supplier> update(String id, Supplier supplier) {
        String ubigeoCode = safeTrim(supplier.getUbigeoCode());

        return findById(id)
                .flatMap(existing -> validateUbigeoCode(ubigeoCode)
                        .then(validateDuplicatesForUpdate(id, supplier))
                        .then(Mono.defer(() -> {
                            existing.setCommercialName(supplier.getCommercialName());
                            existing.setPhone(supplier.getPhone());
                            existing.setEmail(supplier.getEmail());
                            existing.setUbigeoCode(ubigeoCode);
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

    private byte[] buildExcel(List<Supplier> suppliers) throws Exception {
        // Colores corporativos
        java.awt.Color headerBg = new java.awt.Color(15, 61, 46);  // #0F3D2E verde oscuro
        java.awt.Color headerFg = java.awt.Color.WHITE;

        String[] headers = {
                "Nombre comercial", "RUC", "Telefono",
                "Email", "Direccion", "Ubigeo", "Estado"
        };

        try (XSSFWorkbook wb = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            XSSFSheet sheet = wb.createSheet("Proveedores");

            // --- Estilo de encabezado: negrita, fondo verde oscuro, texto blanco ---
            XSSFCellStyle headerStyle = wb.createCellStyle();
            XSSFFont headerFont = wb.createFont();
            headerFont.setBold(true);
            headerFont.setColor(new XSSFColor(headerFg, new DefaultIndexedColorMap()));
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(
                    new XSSFColor(headerBg, new DefaultIndexedColorMap()));
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            headerStyle.setBorderBottom(BorderStyle.THIN);

            // --- Estilo de datos ---
            XSSFCellStyle dataStyle = wb.createCellStyle();
            dataStyle.setBorderBottom(BorderStyle.HAIR);
            dataStyle.setBorderRight(BorderStyle.HAIR);

            // --- Fila de encabezado ---
            XSSFRow headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                XSSFCell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // --- Filas de datos ---
            int rowIdx = 1;
            for (Supplier s : suppliers) {
                XSSFRow row = sheet.createRow(rowIdx++);
                setCell(row, 0, s.getCommercialName(), dataStyle);
                setCell(row, 1, s.getRuc(),            dataStyle);
                setCell(row, 2, s.getPhone(),          dataStyle);
                setCell(row, 3, s.getEmail(),          dataStyle);
                setCell(row, 4, s.getAddress(),        dataStyle);
                setCell(row, 5, s.getUbigeoCode(),     dataStyle);
                setCell(row, 6, s.getState(),          dataStyle);
            }

            // --- Autoajuste de columnas ---
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
                sheet.setColumnWidth(i, sheet.getColumnWidth(i) + 512);
            }

            // --- Filtros activados ---
            sheet.setAutoFilter(
                    new CellRangeAddress(0, 0, 0, headers.length - 1));

            wb.write(out);
            return out.toByteArray();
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

    private byte[] buildPdf(List<Supplier> suppliers) throws Exception {
        Color headerBg = new Color(15, 61, 46);   // verde oscuro #0F3D2E
        Color headerFg = Color.WHITE;
        Color rowOdd   = new Color(232, 245, 240);
        Color rowEven  = Color.WHITE;

        String[] pdfHeaders = {
                "Nombre comercial", "RUC", "Telefono",
                "Email", "Direccion", "Ubigeo", "Estado"
        };
        float[] colWidths = {3.5f, 1.5f, 1.3f, 3f, 3.5f, 1.3f, 1f};

        ByteArrayOutputStream out = new ByteArrayOutputStream();

        // A4 horizontal (landscape)
        Rectangle pageSize = PageSize.A4.rotate();
        Document doc = new Document(pageSize, 36, 36, 54, 36);
        PdfWriter writer = PdfWriter.getInstance(doc, out);

        // Pie de pagina con numero de pagina
        writer.setPageEvent(new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter w, Document d) {
                PdfContentByte cb = w.getDirectContent();
                Font footerFont = FontFactory.getFont(
                        FontFactory.HELVETICA, 8, Color.GRAY);
                Phrase footer = new Phrase("Pagina " + w.getPageNumber(), footerFont);
                ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT, footer,
                        d.right(), d.bottom() - 20, 0);
            }
        });

        doc.open();

        // --- Titulo ---
        Font titleFont = FontFactory.getFont(
                FontFactory.HELVETICA_BOLD, 14, headerBg);
        Paragraph title = new Paragraph(
                "Los Queens Agro S.A.C. - Reporte de Proveedores", titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(4);
        doc.add(title);

        // --- Fecha y hora de generacion ---
        Font dateFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
        String now = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
        Paragraph dateP = new Paragraph("Generado: " + now, dateFont);
        dateP.setAlignment(Element.ALIGN_CENTER);
        dateP.setSpacingAfter(12);
        doc.add(dateP);

        // --- Tabla ---
        PdfPTable table = new PdfPTable(pdfHeaders.length);
        table.setWidthPercentage(100);
        table.setWidths(colWidths);
        table.setHeaderRows(1);

        Font thFont = FontFactory.getFont(
                FontFactory.HELVETICA_BOLD, 8, headerFg);
        for (String h : pdfHeaders) {
            PdfPCell cell = new PdfPCell(new Phrase(h, thFont));
            cell.setBackgroundColor(headerBg);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setPadding(5);
            table.addCell(cell);
        }

        Font tdFont = FontFactory.getFont(
                FontFactory.HELVETICA, 7.5f, Color.BLACK);
        int idx = 0;
        for (Supplier s : suppliers) {
            Color rowBg = (idx % 2 == 0) ? rowOdd : rowEven;
            String[] values = {
                    s.getCommercialName(),
                    s.getRuc(),
                    s.getPhone(),
                    s.getEmail(),
                    s.getAddress(),
                    s.getUbigeoCode(),
                    s.getState()
            };
            for (String v : values) {
                PdfPCell cell = new PdfPCell(
                        new Phrase(v != null ? v : "", tdFont));
                cell.setBackgroundColor(rowBg);
                cell.setPadding(4);
                table.addCell(cell);
            }
            idx++;
        }
        doc.add(table);

        // --- Total de registros ---
        Font totalFont = FontFactory.getFont(
                FontFactory.HELVETICA_BOLD, 9, Color.DARK_GRAY);
        Paragraph total = new Paragraph(
                "\nTotal de registros: " + suppliers.size(), totalFont);
        total.setAlignment(Element.ALIGN_RIGHT);
        doc.add(total);

        doc.close();
        return out.toByteArray();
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
        List<String> values = parseCsvLine(line);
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
                    .ubigeoCode(required(values.get(5), "ubigeo_code", lineNumber))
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

    private List<String> parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    value.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (c == ',' && !quoted) {
                values.add(value.toString().trim());
                value.setLength(0);
            } else {
                value.append(c);
            }
        }
        if (quoted) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "CSV con comillas sin cerrar");
        }
        values.add(value.toString().trim());
        return values;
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
                csvValue(s.getUbigeoCode()),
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

    private Mono<Void> validateUbigeoCode(String ubigeoCode) {
        if (ubigeoCode == null || ubigeoCode.isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El codigo de ubigeo es obligatorio"));
        }
        return ubigeoRepository.findByCode(ubigeoCode)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "El codigo de ubigeo no existe")))
                .then();
    }

    private String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}