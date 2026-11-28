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
import pe.edu.vallegrande.losqueensagro.model.GeographicLocation;
import pe.edu.vallegrande.losqueensagro.repository.mongo.GeographicLocationRepository;
import pe.edu.vallegrande.losqueensagro.service.GeographicLocationService;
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
public class GeographicLocationServiceImpl implements GeographicLocationService {

    private static final String ACTIVE = "A";
    private static final String INACTIVE = "I";

    private static final String CSV_HEADER = "code,region,province,district";

    private final GeographicLocationRepository geographicLocationRepository;

    @Override
    public Flux<GeographicLocation> findAll() {
        return geographicLocationRepository.findAll();
    }

    @Override
    public Mono<GeographicLocation> findById(String id) {
        return geographicLocationRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Ubigeo no encontrado")));
    }

    @Override
    public Mono<GeographicLocation> findByCode(String code) {
        return geographicLocationRepository.findByCode(code);
    }

    @Override
    public Mono<GeographicLocation> create(GeographicLocation geographicLocation) {
        String code = safeTrim(geographicLocation.getCode());
        return checkDuplicate(geographicLocationRepository.existsByCode(code),
                "Ya existe un ubigeo registrado con el código ingresado")
                .then(Mono.defer(() -> {
                    geographicLocation.setCode(code);
                    geographicLocation.setRegion(safeTrim(geographicLocation.getRegion()));
                    geographicLocation.setProvince(safeTrim(geographicLocation.getProvince()));
                    geographicLocation.setDistrict(safeTrim(geographicLocation.getDistrict()));
                    geographicLocation.setState(ACTIVE);
                    geographicLocation.setCreatedDate(LocalDateTime.now());
                    return geographicLocationRepository.save(geographicLocation);
                }));
    }

    @Override
    public Mono<GeographicLocation> update(String id, GeographicLocation geographicLocation) {
        String code = safeTrim(geographicLocation.getCode());
        return findById(id)
                .flatMap(existing -> checkDuplicate(
                        geographicLocationRepository.existsByCodeAndIdNot(code, id),
                        "Ya existe otro ubigeo registrado con el código ingresado")
                        .then(Mono.defer(() -> {
                            existing.setCode(code);
                            existing.setRegion(safeTrim(geographicLocation.getRegion()));
                            existing.setProvince(safeTrim(geographicLocation.getProvince()));
                            existing.setDistrict(safeTrim(geographicLocation.getDistrict()));
                            existing.setUpdateDate(LocalDateTime.now());
                            return geographicLocationRepository.save(existing);
                        })));
    }

    @Override
    public Mono<GeographicLocation> delete(String id) {
        return findById(id)
                .flatMap(existing -> {
                    existing.setState(INACTIVE);
                    existing.setDeletedDate(LocalDateTime.now());
                    return geographicLocationRepository.save(existing);
                });
    }

    @Override
    public Mono<GeographicLocation> restore(String id) {
        return findById(id)
                .flatMap(existing -> {
                    existing.setState(ACTIVE);
                    existing.setRestoredDate(LocalDateTime.now());
                    return geographicLocationRepository.save(existing);
                });
    }

    @Override
    public Flux<GeographicLocation> findByState(String state) {
        return geographicLocationRepository.findByState(state);
    }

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
                .flatMap(this::parseAndImportGeographicLocations);
    }

    private Mono<String> parseAndImportGeographicLocations(String content) {
        List<String> lines = contentLines(content);
        validateCsvHeader(lines);
        List<GeographicLocation> geographicLocations = parseGeographicLocations(lines);
        return importGeographicLocations(geographicLocations);
    }

    private List<String> contentLines(String content) {
        List<String> lines = content.lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();
        if (lines.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El archivo CSV está vacío");
        }
        return lines;
    }

    private void validateCsvHeader(List<String> lines) {
        if (!CSV_HEADER.equalsIgnoreCase(lines.getFirst())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El encabezado debe ser: " + CSV_HEADER);
        }
    }

    private List<GeographicLocation> parseGeographicLocations(List<String> lines) {
        List<GeographicLocation> geographicLocations = new ArrayList<>(lines.size() - 1);
        for (int i = 1; i < lines.size(); i++) {
            geographicLocations.add(parseGeographicLocation(i + 1, lines.get(i)));
        }
        return geographicLocations;
    }

    private Mono<String> importGeographicLocations(List<GeographicLocation> geographicLocations) {
        int[] counters = new int[2]; // [0] = importados, [1] = omitidos
        return Flux.fromIterable(geographicLocations)
                .concatMap(location -> geographicLocationRepository.existsByCode(location.getCode())
                        .flatMap(exists -> {
                            if (Boolean.TRUE.equals(exists)) {
                                counters[1]++;
                                return Mono.just(false);
                            } else {
                                return create(location)
                                        .doOnSuccess(saved -> counters[0]++)
                                        .thenReturn(true);
                            }
                        }))
                .then(Mono.fromCallable(() ->
                        "Se importaron " + counters[0] + " ubigeos en MongoDB (" +
                                counters[1] + " omitidos por ya existir)"));
    }

    private GeographicLocation parseGeographicLocation(int lineNumber, String line) {
        List<String> values = CsvLineParser.parseLine(line);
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

        return GeographicLocation.builder()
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
        return geographicLocationRepository.findAll()
                .map(this::toCsvRow)
                .collectList()
                .map(rows -> {
                    List<String> lines = new ArrayList<>(rows.size() + 1);
                    lines.add("code,region,province,district,state");
                    lines.addAll(rows);
                    return String.join("\n", lines) + "\n";
                });
    }

    private String toCsvRow(GeographicLocation u) {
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
        return geographicLocationRepository.findAll()
                .collectList()
                .flatMap(geographicLocations -> Mono.fromCallable(() -> buildExcel(geographicLocations))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private byte[] buildExcel(List<GeographicLocation> geographicLocations) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            XSSFSheet sheet = workbook.createSheet("Ubigeos");
            XSSFCellStyle headerStyle = createHeaderStyle(workbook);
            XSSFCellStyle dataStyle = createDataStyle(workbook);
            writeExcelHeader(sheet, headerStyle);
            writeExcelRows(sheet, geographicLocations, dataStyle);
            resizeExcelColumns(sheet);
            sheet.setAutoFilter(new CellRangeAddress(0, 0, 0, EXCEL_HEADERS.length - 1));
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private static final String[] EXCEL_HEADERS = {"Código", "Región", "Provincia", "Distrito", "Estado"};

    private XSSFCellStyle createHeaderStyle(XSSFWorkbook workbook) {
        XSSFCellStyle style = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        font.setBold(true);
        font.setColor(new XSSFColor(Color.WHITE, new DefaultIndexedColorMap()));
        style.setFont(font);
        style.setFillForegroundColor(new XSSFColor(new Color(15, 61, 46), new DefaultIndexedColorMap()));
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

    private void writeExcelRows(
            XSSFSheet sheet,
            List<GeographicLocation> geographicLocations,
            XSSFCellStyle style) {
        int rowIndex = 1;
        for (GeographicLocation location : geographicLocations) {
            XSSFRow row = sheet.createRow(rowIndex++);
            setCell(row, 0, location.getCode(), style);
            setCell(row, 1, location.getRegion(), style);
            setCell(row, 2, location.getProvince(), style);
            setCell(row, 3, location.getDistrict(), style);
            setCell(row, 4, location.getState(), style);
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
    // EXPORTACIÓN PDF (OpenPDF en boundedElastic)
    // ===========================================================================

    @Override
    public Mono<byte[]> exportToPdf() {
        return geographicLocationRepository.findAll()
                .collectList()
                .flatMap(geographicLocations -> Mono.fromCallable(() -> buildPdf(geographicLocations))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private byte[] buildPdf(List<GeographicLocation> geographicLocations) throws DocumentException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4.rotate(), 36, 36, 54, 36);
        configurePdfWriter(document, output);
        document.open();
        addPdfTitle(document);
        addPdfTimestamp(document);
        document.add(buildPdfTable(geographicLocations));
        addPdfRecordCount(document, geographicLocations.size());
        document.close();
        return output.toByteArray();
    }

    private void configurePdfWriter(Document document, ByteArrayOutputStream output) throws DocumentException {
        PdfWriter writer = PdfWriter.getInstance(document, output);
        writer.setPageEvent(new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter currentWriter, Document currentDocument) {
                PdfContentByte content = currentWriter.getDirectContent();
                Font footerFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY);
                Phrase footer = new Phrase("Página " + currentWriter.getPageNumber(), footerFont);
                ColumnText.showTextAligned(content, Element.ALIGN_RIGHT, footer,
                        currentDocument.right(), currentDocument.bottom() - 20, 0);
            }
        });
    }

    private void addPdfTitle(Document document) throws DocumentException {
        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, new Color(15, 61, 46));
        Paragraph title = new Paragraph("Los Queens Agro S.A.C. - Reporte de Ubigeos", titleFont);
        title.setAlignment(Element.ALIGN_CENTER);
        title.setSpacingAfter(4);
        document.add(title);
    }

    private void addPdfTimestamp(Document document) throws DocumentException {
        Font dateFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
        Paragraph date = new Paragraph("Generado: " + timestamp, dateFont);
        date.setAlignment(Element.ALIGN_CENTER);
        date.setSpacingAfter(12);
        document.add(date);
    }

    private PdfPTable buildPdfTable(List<GeographicLocation> geographicLocations) throws DocumentException {
        PdfPTable table = new PdfPTable(PDF_HEADERS.length);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{2f, 3f, 3f, 3.5f, 1.2f});
        table.setHeaderRows(1);
        addPdfHeader(table);
        addPdfRows(table, geographicLocations);
        return table;
    }

    private void addPdfHeader(PdfPTable table) {
        Font font = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
        for (String header : PDF_HEADERS) {
            PdfPCell cell = new PdfPCell(new Phrase(header, font));
            cell.setBackgroundColor(new Color(15, 61, 46));
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            cell.setPadding(5);
            table.addCell(cell);
        }
    }

    private void addPdfRows(PdfPTable table, List<GeographicLocation> geographicLocations) {
        Font font = FontFactory.getFont(FontFactory.HELVETICA, 8f, Color.BLACK);
        for (int index = 0; index < geographicLocations.size(); index++) {
            GeographicLocation location = geographicLocations.get(index);
            Color rowColor = index % 2 == 0 ? new Color(232, 245, 240) : Color.WHITE;
            addPdfRow(table, location, rowColor, font);
        }
    }

    private void addPdfRow(PdfPTable table, GeographicLocation location, Color rowColor, Font font) {
        String[] values = {
                location.getCode(), location.getRegion(), location.getProvince(),
                location.getDistrict(), location.getState()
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

    private static final String[] PDF_HEADERS = {"Código", "Región", "Provincia", "Distrito", "Estado"};

    // ===========================================================================
    // Helpers CSV y validación
    // ===========================================================================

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