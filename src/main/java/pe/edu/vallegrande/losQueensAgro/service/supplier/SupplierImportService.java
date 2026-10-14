package pe.edu.vallegrande.losQueensAgro.service.supplier;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losQueensAgro.dto.ImportErrorDto;
import pe.edu.vallegrande.losQueensAgro.dto.ImportResultDto;
import pe.edu.vallegrande.losQueensAgro.model.Supplier;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.SupplierRepository;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Servicio para importacion masiva de proveedores desde archivos Excel (.xlsx) y CSV.
 * El procesamiento bloqueante se ejecuta en Schedulers.boundedElastic().
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SupplierImportService {

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024L;
    private static final String ACTIVE = "A";

    private static final Pattern RUC_PATTERN    = Pattern.compile("^\\d{11}$");
    private static final Pattern PHONE_PATTERN  = Pattern.compile("^\\d{9}$");
    private static final Pattern UBIGEO_PATTERN = Pattern.compile("^\\d{6}$");
    private static final Pattern EMAIL_PATTERN  = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final List<String> EXPECTED_HEADERS = List.of(
            "commercialName", "ruc", "phone", "email", "address", "ubigeoCode");

    private final SupplierRepository supplierRepository;

    public Mono<ImportResultDto> importFile(FilePart filePart) {
        String filename = filePart.filename().toLowerCase();
        boolean isXlsx = filename.endsWith(".xlsx");
        boolean isCsv  = filename.endsWith(".csv");

        if (!isXlsx && !isCsv) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Formato no soportado. Solo se aceptan archivos .xlsx y .csv"));
        }

        return DataBufferUtils.join(filePart.content())
                .flatMap(dataBuffer -> {
                    byte[] bytes = new byte[dataBuffer.readableByteCount()];
                    dataBuffer.read(bytes);
                    dataBuffer.readableByteCount();
                    DataBufferUtils.release(dataBuffer);

                    if (bytes.length == 0) {
                        return Mono.error(new ResponseStatusException(
                                HttpStatus.BAD_REQUEST, "El archivo esta vacio"));
                    }
                    if (bytes.length > MAX_FILE_SIZE) {
                        return Mono.error(new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "El archivo supera el limite de 5 MB"));
                    }
                    return isXlsx ? processXlsx(bytes) : processCsv(bytes);
                });
    }

    public Mono<byte[]> generateTemplate() {
        return Mono.fromCallable(() -> {
            try (XSSFWorkbook wb = new XSSFWorkbook();
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {

                Sheet sheet = wb.createSheet("Proveedores");
                CellStyle headerStyle = wb.createCellStyle();
                Font font = wb.createFont();
                font.setBold(true);
                headerStyle.setFont(font);

                Row headerRow = sheet.createRow(0);
                for (int i = 0; i < EXPECTED_HEADERS.size(); i++) {
                    Cell cell = headerRow.createCell(i);
                    cell.setCellValue(EXPECTED_HEADERS.get(i));
                    cell.setCellStyle(headerStyle);
                }

                Row exampleRow = sheet.createRow(1);
                exampleRow.createCell(0).setCellValue("Agro La Esperanza S.A.C.");
                exampleRow.createCell(1).setCellValue("20601234567");
                exampleRow.createCell(2).setCellValue("987654321");
                exampleRow.createCell(3).setCellValue("contacto@laesperanza.pe");
                exampleRow.createCell(4).setCellValue("Av. Los Alamos 123, Lima");
                exampleRow.createCell(5).setCellValue("150101");

                for (int i = 0; i < EXPECTED_HEADERS.size(); i++) {
                    sheet.autoSizeColumn(i);
                }
                wb.write(out);
                return out.toByteArray();
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }

    private Mono<ImportResultDto> processXlsx(byte[] bytes) {
        return Mono.fromCallable(() -> {
            try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
                Sheet sheet = wb.getSheetAt(0);
                if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "El archivo Excel esta vacio");
                }
                validateExcelHeaders(sheet.getRow(0));
                List<ImportRow> rows = new ArrayList<>();
                for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                    Row row = sheet.getRow(i);
                    if (row == null || isRowEmpty(row)) continue;
                    Map<String, String> map = new LinkedHashMap<>();
                    for (int j = 0; j < EXPECTED_HEADERS.size(); j++) {
                        map.put(EXPECTED_HEADERS.get(j), getCellString(row.getCell(j)));
                    }
                    rows.add(new ImportRow(i + 1, map));
                }
                return rows;
            } catch (ResponseStatusException e) {
                throw e;
            } catch (Exception e) {
                log.error("Error leyendo xlsx", e);
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "El archivo Excel es invalido o esta corrupto");
            }
        })
        .subscribeOn(Schedulers.boundedElastic())
        .flatMap(this::persistRows);
    }

    private Mono<ImportResultDto> processCsv(byte[] bytes) {
        return Mono.fromCallable(() -> {
            String content = new String(bytes, StandardCharsets.UTF_8);
            if (!content.isEmpty() && content.charAt(0) == '\uFEFF') {
                content = content.substring(1);
            }
            char delimiter = detectDelimiter(content);
            try (Reader reader = new StringReader(content);
                 CSVParser parser = CSVFormat.DEFAULT.builder()
                         .setDelimiter(delimiter)
                         .setHeader()
                         .setSkipHeaderRecord(true)
                         .setTrim(true)
                         .setIgnoreEmptyLines(true)
                         .build()
                         .parse(reader)) {

                List<String> actualHeaders = parser.getHeaderNames();
                if (actualHeaders.size() != EXPECTED_HEADERS.size()
                        || !EXPECTED_HEADERS.equals(actualHeaders)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Encabezados CSV invalidos. Se esperaban, en este orden: "
                                    + EXPECTED_HEADERS);
                }
                List<ImportRow> rows = new ArrayList<>();
                for (var record : parser) {
                    Map<String, String> map = new LinkedHashMap<>();
                    for (String header : EXPECTED_HEADERS) {
                        map.put(header, record.get(header));
                    }
                    rows.add(new ImportRow((int) record.getRecordNumber() + 1, map));
                }
                return rows;
            } catch (ResponseStatusException e) {
                throw e;
            } catch (Exception e) {
                log.error("Error leyendo csv", e);
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "El archivo CSV es invalido o esta corrupto");
            }
        })
        .subscribeOn(Schedulers.boundedElastic())
        .flatMap(this::persistRows);
    }

    private Mono<ImportResultDto> persistRows(List<ImportRow> rows) {
        if (rows.isEmpty()) {
            return Mono.just(ImportResultDto.builder()
                    .totalRows(0).imported(0).skipped(0).errors(List.of()).build());
        }
        List<ImportErrorDto> errors = new ArrayList<>();
        Set<String> seenRucs = new HashSet<>();

        return supplierRepository.findAll()
                .map(Supplier::getRuc)
                .collect(HashSet<String>::new, HashSet::add)
                .flatMap(existingRucs -> {
                    List<Supplier> toSave = new ArrayList<>();
                    for (ImportRow importRow : rows) {
                        List<ImportErrorDto> rowErrors = validateRow(importRow.values(),
                                importRow.rowNumber(), existingRucs, seenRucs);
                        if (!rowErrors.isEmpty()) {
                            errors.addAll(rowErrors);
                            continue;
                        }
                        Map<String, String> row = importRow.values();
                        String ruc = row.get("ruc").trim();
                        seenRucs.add(ruc);
                        existingRucs.add(ruc);
                        toSave.add(Supplier.builder()
                                .commercialName(row.get("commercialName").trim())
                                .ruc(ruc)
                                .phone(row.get("phone").trim())
                                .email(row.get("email").trim())
                                .address(row.get("address").trim())
                                .ubigeoCode(row.get("ubigeoCode").trim())
                                .state(ACTIVE)
                                .createdDate(LocalDateTime.now())
                                .build());
                    }

                    int totalRows = rows.size();
                    int skippedRows = totalRows - toSave.size();

                    if (toSave.isEmpty()) {
                        return Mono.just(ImportResultDto.builder()
                                .totalRows(totalRows).imported(0).skipped(skippedRows).errors(errors).build());
                    }

                    return supplierRepository.saveAll(toSave).count()
                            .map(saved -> ImportResultDto.builder()
                                    .totalRows(totalRows)
                                    .imported(saved.intValue())
                                    .skipped(skippedRows)
                                    .errors(errors)
                                    .build());
                });
    }

    private List<ImportErrorDto> validateRow(Map<String, String> row, int rowNum,
                                             Set<String> existingRucs, Set<String> seenRucs) {
        List<ImportErrorDto> errs = new ArrayList<>();
        String commercialName = row.getOrDefault("commercialName", "").trim();
        String ruc            = row.getOrDefault("ruc", "").trim();
        String phone          = row.getOrDefault("phone", "").trim();
        String email          = row.getOrDefault("email", "").trim();
        String ubigeoCode     = row.getOrDefault("ubigeoCode", "").trim();

        if (commercialName.isBlank()) {
            errs.add(new ImportErrorDto(rowNum, "commercialName", "El nombre comercial es obligatorio"));
        }
        if (ruc.isBlank()) {
            errs.add(new ImportErrorDto(rowNum, "ruc", "El RUC es obligatorio"));
        } else if (!RUC_PATTERN.matcher(ruc).matches()) {
            errs.add(new ImportErrorDto(rowNum, "ruc", "El RUC debe tener exactamente 11 digitos numericos"));
        } else if (existingRucs.contains(ruc) || seenRucs.contains(ruc)) {
            errs.add(new ImportErrorDto(rowNum, "ruc", "RUC duplicado: ya existe en la base de datos o en este archivo"));
        }
        if (!phone.isBlank() && !PHONE_PATTERN.matcher(phone).matches()) {
            errs.add(new ImportErrorDto(rowNum, "phone", "El telefono debe tener exactamente 9 digitos"));
        }
        if (!email.isBlank() && !EMAIL_PATTERN.matcher(email).matches()) {
            errs.add(new ImportErrorDto(rowNum, "email", "El correo electronico no tiene un formato valido"));
        }
        if (!ubigeoCode.isBlank() && !UBIGEO_PATTERN.matcher(ubigeoCode).matches()) {
            errs.add(new ImportErrorDto(rowNum, "ubigeoCode", "El codigo ubigeo debe tener exactamente 6 digitos"));
        }
        return errs;
    }

    private void validateExcelHeaders(Row headerRow) {
        if (headerRow == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El archivo no contiene encabezados");
        }
        for (int i = 0; i < EXPECTED_HEADERS.size(); i++) {
            String value = getCellString(headerRow.getCell(i)).trim();
            if (!EXPECTED_HEADERS.get(i).equalsIgnoreCase(value)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Encabezado incorrecto en columna " + (i + 1)
                        + ". Esperado: " + EXPECTED_HEADERS.get(i) + ", encontrado: " + value);
            }
        }
    }

    private boolean isRowEmpty(Row row) {
        for (int i = 0; i < EXPECTED_HEADERS.size(); i++) {
            Cell cell = row.getCell(i);
            if (cell != null && !getCellString(cell).isBlank()) return false;
        }
        return true;
    }

    private String getCellString(Cell cell) {
        if (cell == null) return "";
        return switch (cell.getCellType()) {
            case STRING  -> cell.getStringCellValue();
            case NUMERIC -> {
                double d = cell.getNumericCellValue();
                yield (d == Math.floor(d)) ? String.valueOf((long) d) : String.valueOf(d);
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> cell.getCachedFormulaResultType() == CellType.NUMERIC
                    ? String.valueOf((long) cell.getNumericCellValue())
                    : cell.getStringCellValue();
            default -> "";
        };
    }

    private char detectDelimiter(String content) {
        String firstLine = content.lines().findFirst().orElse("");
        long semicolons = firstLine.chars().filter(c -> c == ';').count();
        long commas     = firstLine.chars().filter(c -> c == ',').count();
        return semicolons > commas ? ';' : ',';
    }

    private record ImportRow(int rowNumber, Map<String, String> values) {
    }
}