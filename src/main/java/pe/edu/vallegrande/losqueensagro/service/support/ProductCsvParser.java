package pe.edu.vallegrande.losqueensagro.service.support;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losqueensagro.model.Product;
import reactor.core.publisher.Flux;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class ProductCsvParser {

    private static final String ACTIVE = "A";
    private static final String CSV_HEADER =
            "category_id,supplier_id,name,description,media_unit,"
                    + "unit_price,quantity,expiration_date,state";
    private static final int MIN_IMPORT_RECORDS = 10;
    private static final int FIRST_DATA_ROW_INDEX = 1;
    private static final int CSV_LINE_NUMBER_OFFSET = 2;
    private static final int PRODUCT_COLUMN_COUNT = 9;
    private static final int CATEGORY_COLUMN = 0;
    private static final int SUPPLIER_COLUMN = 1;
    private static final int NAME_COLUMN = 2;
    private static final int DESCRIPTION_COLUMN = 3;
    private static final int MEDIA_UNIT_COLUMN = 4;
    private static final int UNIT_PRICE_COLUMN = 5;
    private static final int QUANTITY_COLUMN = 6;
    private static final int EXPIRATION_DATE_COLUMN = 7;
    private static final int STATE_COLUMN = 8;

    public Flux<Product> parse(String content) {
        List<String> lines = normalizedLines(content);
        validateImportHeader(lines);
        List<String> records = importRecords(lines);
        return toProducts(records);
    }

    private List<String> normalizedLines(String content) {
        if (content == null) {
            return List.of();
        }
        return content.lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();
    }

    private void validateImportHeader(List<String> lines) {
        if (lines.isEmpty()) {
            throw badRequest("El archivo CSV está vacío");
        }
        if (!CSV_HEADER.equalsIgnoreCase(lines.getFirst())) {
            throw badRequest("El encabezado debe ser: " + CSV_HEADER);
        }
    }

    private List<String> importRecords(List<String> lines) {
        List<String> records =
                lines.subList(FIRST_DATA_ROW_INDEX, lines.size());
        if (records.size() < MIN_IMPORT_RECORDS) {
            throw badRequest(
                    "El archivo CSV debe contener al menos "
                            + MIN_IMPORT_RECORDS + " productos");
        }
        return records;
    }

    private Flux<Product> toProducts(List<String> records) {
        return Flux.fromIterable(records)
                .index()
                .map(entry -> parseProduct(
                        entry.getT1().intValue() + CSV_LINE_NUMBER_OFFSET,
                        entry.getT2()));
    }

    private Product parseProduct(int lineNumber, String line) {
        return parseProduct(
                lineNumber,
                CsvLineParser.parseLine(line));
    }

    private Product parseProduct(int lineNumber, List<String> values) {
        validateColumnCount(values, lineNumber);
        try {
            return buildProduct(values, lineNumber);
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw badRequest(
                    "Datos inválidos en la línea " + lineNumber
                            + ": " + exception.getMessage(),
                    exception);
        }
    }

    private void validateColumnCount(
            List<String> values,
            int lineNumber) {
        if (values.size() != PRODUCT_COLUMN_COUNT) {
            throw badRequest(
                    "La línea " + lineNumber + " debe contener "
                            + PRODUCT_COLUMN_COUNT + " columnas");
        }
    }

    private Product buildProduct(List<String> values, int lineNumber) {
        return Product.builder()
                .categoryId(required(values.get(CATEGORY_COLUMN), "category_id", lineNumber))
                .supplierId(required(values.get(SUPPLIER_COLUMN), "supplier_id", lineNumber))
                .name(required(values.get(NAME_COLUMN), "name", lineNumber))
                .description(values.get(DESCRIPTION_COLUMN))
                .mediaUnit(values.get(MEDIA_UNIT_COLUMN))
                .unitPrice(parseDouble(values.get(UNIT_PRICE_COLUMN), "unit_price", lineNumber))
                .quantity(parseInteger(values.get(QUANTITY_COLUMN), "quantity", lineNumber))
                .expirationDate(parseDate(values.get(EXPIRATION_DATE_COLUMN), "expiration_date", lineNumber))
                .state(values.get(STATE_COLUMN).isBlank()
                        ? ACTIVE
                        : values.get(STATE_COLUMN))
                .build();
    }

    private String required(String value, String field, int lineNumber) {
        if (value == null || value.isBlank()) {
            throw badRequest(
                    "El campo " + field + " es obligatorio en la línea " + lineNumber);
        }
        return value;
    }

    private Double parseDouble(String value, String field, int lineNumber) {
        try {
            return Double.valueOf(required(value, field, lineNumber));
        } catch (NumberFormatException exception) {
            throw badRequest(
                    "El campo " + field + " no es numérico en la línea " + lineNumber);
        }
    }

    private Integer parseInteger(String value, String field, int lineNumber) {
        try {
            return Integer.valueOf(required(value, field, lineNumber));
        } catch (NumberFormatException exception) {
            throw badRequest(
                    "El campo " + field + " no es entero en la línea " + lineNumber);
        }
    }

    private LocalDateTime parseDate(String value, String field, int lineNumber) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value);
        } catch (RuntimeException exception) {
            throw badRequest(
                    "El campo " + field
                            + " debe usar formato yyyy-MM-ddTHH:mm:ss en la línea "
                            + lineNumber);
        }
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException badRequest(
            String message,
            RuntimeException cause) {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST, message, cause);
    }
}
