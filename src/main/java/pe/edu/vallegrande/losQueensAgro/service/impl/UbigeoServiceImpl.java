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
import pe.edu.vallegrande.losQueensAgro.model.Ubigeo;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.UbigeoRepository;
import pe.edu.vallegrande.losQueensAgro.service.UbigeoService;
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
public class UbigeoServiceImpl implements UbigeoService {

    private static final String ACTIVE = "A";
    private static final String INACTIVE = "I";

    // Encabezado CSV obligatorio
    private static final String CSV_HEADER = "code,region,province,district";

    private final UbigeoRepository ubigeoRepository;

    // ===========================================================================
    // CRUD existente (sin cambios)
    // ===========================================================================

    @Override
    public Flux<Ubigeo> findAll() {
        return ubigeoRepository.findAll();
    }

    @Override
    public Mono<Ubigeo> findById(String id) {
        return ubigeoRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Ubigeo no encontrado")));
    }

    @Override
    public Mono<Ubigeo> findByCode(String code) {
        return ubigeoRepository.findByCode(code);
    }

    @Override
    public Mono<Ubigeo> create(Ubigeo ubigeo) {
        String code = safeTrim(ubigeo.getCode());
        return checkDuplicate(ubigeoRepository.existsByCode(code),
                "Ya existe un ubigeo registrado con el código ingresado")
                .then(Mono.defer(() -> {
                    ubigeo.setCode(code);
                    ubigeo.setRegion(safeTrim(ubigeo.getRegion()));
                    ubigeo.setProvince(safeTrim(ubigeo.getProvince()));
                    ubigeo.setDistrict(safeTrim(ubigeo.getDistrict()));
                    ubigeo.setState(ACTIVE);
                    ubigeo.setCreatedDate(LocalDateTime.now());
                    return ubigeoRepository.save(ubigeo);
                }));
    }

    @Override
    public Mono<Ubigeo> update(String id, Ubigeo ubigeo) {
        String code = safeTrim(ubigeo.getCode());
        return findById(id)
                .flatMap(existing -> checkDuplicate(
                        ubigeoRepository.existsByCodeAndIdNot(code, id),
                        "Ya existe otro ubigeo registrado con el código ingresado")
                        .then(Mono.defer(() -> {
                            existing.setCode(code);
                            existing.setRegion(safeTrim(ubigeo.getRegion()));
                            existing.setProvince(safeTrim(ubigeo.getProvince()));
                            existing.setDistrict(safeTrim(ubigeo.getDistrict()));
                            existing.setUpdateDate(LocalDateTime.now());
                            return ubigeoRepository.save(existing);
                        })));
    }

    @Override
    public Mono<Ubigeo> delete(String id) {
        return findById(id)
                .flatMap(existing -> {
                    existing.setState(INACTIVE);
                    existing.setDeletedDate(LocalDateTime.now());
                    return ubigeoRepository.save(existing);
                });
    }

    @Override
    public Mono<Ubigeo> restore(String id) {
        return findById(id)
                .flatMap(existing -> {
                    existing.setState(ACTIVE);
                    existing.setRestoredDate(LocalDateTime.now());
                    return ubigeoRepository.save(existing);
                });
    }

    @Override
    public Flux<Ubigeo> findByState(String state) {
        return ubigeoRepository.findByState(state);
    }

    // ===========================================================================
    // IMPORTACIÓN CSV (mismo patrón que Supplier, reutilizando create() existente)
    // ===========================================================================

    @Override
    public Mono<String> importFromCsv(FilePart file) {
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
                .flatMap(this::parseAndImportUbigeos);
    }

    private Mono<String> parseAndImportUbigeos(String content) {
        List<String> lines = content.lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();

        if (lines.isEmpty()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El archivo CSV está vacío"));
        }

        String header = lines.getFirst();
        if (!CSV_HEADER.equalsIgnoreCase(header)) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El encabezado debe ser: " + CSV_HEADER));
        }

        List<Ubigeo> ubigeos = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            ubigeos.add(parseUbigeo(i + 1, lines.get(i)));
        }

        int[] counters = new int[2]; // [0] = importados, [1] = omitidos

        return Flux.fromIterable(ubigeos)
                .concatMap(u -> ubigeoRepository.existsByCode(u.getCode())
                        .flatMap(exists -> {
                            if (Boolean.TRUE.equals(exists)) {
                                counters[1]++;
                                return Mono.just(false);
                            } else {
                                return create(u)
                                        .doOnSuccess(saved -> counters[0]++)
                                        .thenReturn(true);
                            }
                        }))
                .then(Mono.fromCallable(() ->
                        "Se importaron " + counters[0] + " ubigeos en MongoDB (" +
                                counters[1] + " omitidos por ya existir)"));
    }

    private Ubigeo parseUbigeo(int lineNumber, String line) {
        List<String> values = parseCsvLine(line);
        if (values.size() != 4) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La línea " + lineNumber + " debe contener 4 columnas");
        }

        String code = required(values.get(0), "code", lineNumber);
        if (!code.matches("^\\d{6}$")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El código de ubigeo en la línea " + lineNumber + " debe tener exactamente 6 dígitos");
        }

        return Ubigeo.builder()
                .code(code)
                .region(required(values.get(1), "region", lineNumber))
                .province(required(values.get(2), "province", lineNumber))
                .district(required(values.get(3), "district", lineNumber))
                .build();
    }

    // ===========================================================================
    // EXPORTACIÓN CSV
    // ===========================================================================

    @Override
    public Mono<String> exportToCsv() {
        return ubigeoRepository.findAll()
                .map(this::toCsvRow)
                .collectList()
                .map(rows -> {
                    List<String> lines = new ArrayList<>(rows.size() + 1);
                    lines.add("code,region,province,district,state");
                    lines.addAll(rows);
                    return String.join("\n", lines) + "\n";
                });
    }

    private String toCsvRow(Ubigeo u) {
        return String.join(",",
                csvValue(u.getCode()),
                csvValue(u.getRegion()),
                csvValue(u.getProvince()),
                csvValue(u.getDistrict()),
                csvValue(u.getState()));
    }

    // ===========================================================================
    // EXPORTACIÓN EXCEL (Apache POI en boundedElastic)
    // ===========================================================================

    @Override
    public Mono<byte[]> exportToExcel() {
        return ubigeoRepository.findAll()
                .collectList()
                .flatMap(ubigeos -> Mono.fromCallable(() -> buildExcel(ubigeos))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private byte[] buildExcel(List<Ubigeo> ubigeos) throws Exception {
        Color headerBg = new Color(15, 61, 46); // #0F3D2E verde corporativo
        Color headerFg = Color.WHITE;

        String[] headers = {"Código", "Región", "Provincia", "Distrito", "Estado"};

        try (XSSFWorkbook wb = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            XSSFSheet sheet = wb.createSheet("Ubigeos");

            // Estilo encabezado
            XSSFCellStyle headerStyle = wb.createCellStyle();
            XSSFFont headerFont = wb.createFont();
            headerFont.setBold(true);
            headerFont.setColor(new XSSFColor(headerFg, new DefaultIndexedColorMap()));
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(new XSSFColor(headerBg, new DefaultIndexedColorMap()));
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            headerStyle.setBorderBottom(BorderStyle.THIN);

            // Estilo datos
            XSSFCellStyle dataStyle = wb.createCellStyle();
            dataStyle.setBorderBottom(BorderStyle.HAIR);
            dataStyle.setBorderRight(BorderStyle.HAIR);

            // Fila de encabezados
            XSSFRow headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                XSSFCell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // Filas de datos
            int rowIdx = 1;
            for (Ubigeo u : ubigeos) {
                XSSFRow row = sheet.createRow(rowIdx++);
                setCell(row, 0, u.getCode(), dataStyle);
                setCell(row, 1, u.getRegion(), dataStyle);
                setCell(row, 2, u.getProvince(), dataStyle);
                setCell(row, 3, u.getDistrict(), dataStyle);
                setCell(row, 4, u.getState(), dataStyle);
            }

            // Autoajuste de columnas
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
                sheet.setColumnWidth(i, sheet.getColumnWidth(i) + 512);
            }

            // Filtros automáticos
            sheet.setAutoFilter(new CellRangeAddress(0, 0, 0, headers.length - 1));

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
    // EXPORTACIÓN PDF (OpenPDF en boundedElastic)
    // ===========================================================================

    @Override
    public Mono<byte[]> exportToPdf() {
        return ubigeoRepository.findAll()
                .collectList()
                .flatMap(ubigeos -> Mono.fromCallable(() -> buildPdf(ubigeos))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private byte[] buildPdf(List<Ubigeo> ubigeos) throws Exception {
        Color headerBg = new Color(15, 61, 46); // #0F3D2E verde oscuro
        Color headerFg = Color.WHITE;
        Color rowOdd   = new Color(232, 245, 240);
        Color rowEven  = Color.WHITE;

        String[] pdfHeaders = {"Código", "Región", "Provincia", "Distrito", "Estado"};
        float[] colWidths = {2f, 3f, 3f, 3.5f, 1.2f};

        ByteArrayOutputStream out = new ByteArrayOutputStream();

        Rectangle pageSize = PageSize.A4.rotate();
        Document doc = new Document(pageSize, 36, 36, 54, 36);
        PdfWriter writer = PdfWriter.getInstance(doc, out);

        writer.setPageEvent(new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter w, Document d) {
                PdfContentByte cb = w.getDirectContent();
                Font footerFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY);
                Phrase footer = new Phrase("Página " + w.getPageNumber(), footerFont);
                ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT, footer,
                        d.right(), d.bottom() - 20, 0);
            }
        });

        doc.open();

        // Título
        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, headerBg);
        Paragraph title = new Paragraph("Los Queens Agro S.A.C. - Reporte de Ubigeos", titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(4);
        doc.add(title);

        // Fecha y hora
        Font dateFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
        Paragraph dateP = new Paragraph("Generado: " + now, dateFont);
        dateP.setAlignment(Element.ALIGN_CENTER);
        dateP.setSpacingAfter(12);
        doc.add(dateP);

        // Tabla
        PdfPTable table = new PdfPTable(pdfHeaders.length);
        table.setWidthPercentage(100);
        table.setWidths(colWidths);
        table.setHeaderRows(1);

        Font thFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, headerFg);
        for (String h : pdfHeaders) {
            PdfPCell cell = new PdfPCell(new Phrase(h, thFont));
            cell.setBackgroundColor(headerBg);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setPadding(5);
            table.addCell(cell);
        }

        Font tdFont = FontFactory.getFont(FontFactory.HELVETICA, 8f, Color.BLACK);
        int idx = 0;
        for (Ubigeo u : ubigeos) {
            Color rowBg = (idx % 2 == 0) ? rowOdd : rowEven;
            String[] values = {
                    u.getCode(),
                    u.getRegion(),
                    u.getProvince(),
                    u.getDistrict(),
                    u.getState()
            };
            for (String v : values) {
                PdfPCell cell = new PdfPCell(new Phrase(v != null ? v : "", tdFont));
                cell.setBackgroundColor(rowBg);
                cell.setPadding(4);
                table.addCell(cell);
            }
            idx++;
        }
        doc.add(table);

        // Total
        Font totalFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.DARK_GRAY);
        Paragraph total = new Paragraph("\nTotal de registros: " + ubigeos.size(), totalFont);
        total.setAlignment(Element.ALIGN_RIGHT);
        doc.add(total);

        doc.close();
        return out.toByteArray();
    }

    // ===========================================================================
    // Helpers CSV y validación
    // ===========================================================================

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
                    "El campo " + field + " es obligatorio en la línea " + lineNumber);
        }
        return value.trim();
    }

    private String csvValue(Object value) {
        if (value == null) return "";
        String text = value.toString();
        if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    private Mono<Void> checkDuplicate(Mono<Boolean> existsMono, String errorMessage) {
        return existsMono.flatMap(exists -> {
            if (Boolean.TRUE.equals(exists)) {
                return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMessage));
            }
            return Mono.empty();
        });
    }

    private String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}