package pe.edu.vallegrande.losqueensagro.service.support;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losqueensagro.model.GeographicLocation;
import reactor.core.publisher.Flux;

import java.util.List;

@Component
public class GeographicLocationCsvParser {

    private static final String ACTIVE = "A";
    private static final String CSV_HEADER = "code,region,province,district";
    private static final String UBIGEO_CODE_PATTERN = "^\\d{6}$";
    private static final int CSV_COLUMN_COUNT = 4;
    private static final int CSV_LINE_NUMBER_OFFSET = 2;
    private static final int CODE_COLUMN = 0;
    private static final int REGION_COLUMN = 1;
    private static final int PROVINCE_COLUMN = 2;
    private static final int DISTRICT_COLUMN = 3;

    public Flux<GeographicLocation> parse(String content) {
        List<String> lines = normalizedLines(content);
        validateHeader(lines);
        return toLocations(lines);
    }

    private List<String> normalizedLines(String content) {
        if (content == null) {
            throw badRequest("El archivo CSV está vacío");
        }
        List<String> lines = content.lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();
        if (lines.isEmpty()) {
            throw badRequest("El archivo CSV está vacío");
        }
        return lines;
    }

    private void validateHeader(List<String> lines) {
        if (!CSV_HEADER.equalsIgnoreCase(lines.getFirst())) {
            throw badRequest("El encabezado debe ser: " + CSV_HEADER);
        }
    }

    private Flux<GeographicLocation> toLocations(List<String> lines) {
        return Flux.fromIterable(lines.subList(1, lines.size()))
                .index()
                .map(entry -> parseLocation(
                        entry.getT1().intValue() + CSV_LINE_NUMBER_OFFSET,
                        entry.getT2()));
    }

    private GeographicLocation parseLocation(int lineNumber, String line) {
        List<String> values = CsvLineParser.parseLine(line);
        validateColumnCount(values, lineNumber);
        String code = requiredValue(values, CODE_COLUMN, "code", lineNumber);
        validateCode(code, lineNumber);
        return GeographicLocation.builder()
                .code(code)
                .region(requiredValue(values, REGION_COLUMN, "region", lineNumber))
                .province(requiredValue(values, PROVINCE_COLUMN, "province", lineNumber))
                .district(requiredValue(values, DISTRICT_COLUMN, "district", lineNumber))
                .state(ACTIVE)
                .build();
    }

    private void validateColumnCount(List<String> values, int lineNumber) {
        if (values.size() != CSV_COLUMN_COUNT) {
            throw badRequest(
                    "La línea " + lineNumber + " debe contener " + CSV_COLUMN_COUNT + " columnas");
        }
    }

    private void validateCode(String code, int lineNumber) {
        if (!code.matches(UBIGEO_CODE_PATTERN)) {
            throw badRequest(
                    "El código de ubigeo en la línea " + lineNumber
                            + " debe tener exactamente 6 dígitos");
        }
    }

    private String requiredValue(
            List<String> values,
            int column,
            String fieldName,
            int lineNumber) {
        String value = values.get(column);
        if (value == null || value.isBlank()) {
            throw badRequest(
                    "El campo " + fieldName + " es obligatorio en la línea " + lineNumber);
        }
        return value.trim();
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
