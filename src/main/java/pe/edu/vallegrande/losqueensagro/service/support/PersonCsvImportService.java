package pe.edu.vallegrande.losqueensagro.service.support;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losqueensagro.model.Person;
import pe.edu.vallegrande.losqueensagro.model.PersonRole;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

@Component
public class PersonCsvImportService {

    private static final int MIN_IMPORT_RECORDS = 10;
    private static final String DEFAULT_PASSWORD = "123456";
    private static final String ACTIVE_STATE = "A";
    private static final String INACTIVE_STATE = "I";
    private static final List<String> IMPORT_HEADERS = List.of(
            "ubigeoCode", "name", "lastName", "documentType", "documentNumber",
            "phone", "email", "role", "street", "password", "state");
    private static final List<String> REQUIRED_HEADERS = List.of(
            "ubigeocode", "name", "lastname", "documenttype", "documentnumber", "role", "state");

    public Mono<Integer> importFromCsv(FilePart file, Function<Person, Mono<Person>> savePerson) {
        if (file == null || file.filename().isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Debe seleccionar un archivo CSV"));
        }
        return file.content()
                .reduce(new StringBuilder(), (content, buffer) -> {
                    byte[] bytes = new byte[buffer.readableByteCount()];
                    buffer.read(bytes);
                    org.springframework.core.io.buffer.DataBufferUtils.release(buffer);
                    content.append(new String(bytes, StandardCharsets.UTF_8));
                    return content;
                })
                .map(StringBuilder::toString)
                .flatMapMany(this::parsePersons)
                .concatMap(savePerson)
                .count()
                .map(Math::toIntExact);
    }

    public Mono<Integer> importBundledCsv(Function<Person, Mono<Person>> savePerson) {
        return Mono.fromCallable(this::readBundledCsv)
                .subscribeOn(Schedulers.boundedElastic())
                .map(bytes -> new String(bytes, StandardCharsets.UTF_8))
                .flatMapMany(this::parsePersons)
                .concatMap(savePerson)
                .count()
                .map(Math::toIntExact);
    }

    private byte[] readBundledCsv() throws IOException {
        ClassPathResource resource = new ClassPathResource("csv/person.csv");
        if (resource.exists()) {
            try (var input = resource.getInputStream()) {
                return input.readAllBytes();
            }
        }

        /*
         * The source-checkout fallback is necessary because CSV files are outside the
         * packaged application resources during direct execution from an IDE.
         */
        java.io.File file = new java.io.File("csv/person.csv");
        if (!file.exists()) {
            throw new IOException("No se encontró el archivo csv/person.csv");
        }
        return java.nio.file.Files.readAllBytes(file.toPath());
    }

    private Flux<Person> parsePersons(String content) {
        List<String> lines = contentLines(content);
        if (lines.isEmpty()) {
            throw badRequest("El archivo CSV está vacío");
        }

        Map<String, Integer> columnIndexes = parseHeaders(lines.getFirst());
        validateRequiredHeaders(columnIndexes);
        List<String> records = lines.subList(1, lines.size());
        if (records.size() < MIN_IMPORT_RECORDS) {
            throw badRequest("El archivo debe contener al menos " + MIN_IMPORT_RECORDS + " personas");
        }
        return Flux.range(0, records.size())
                .map(index -> parsePerson(index + 2, records.get(index), columnIndexes));
    }

    private List<String> contentLines(String content) {
        String normalized = content == null ? "" : content;
        if (!normalized.isEmpty() && normalized.charAt(0) == '\uFEFF') {
            normalized = normalized.substring(1);
        }
        return normalized.lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();
    }

    private Map<String, Integer> parseHeaders(String headerLine) {
        List<String> headers = CsvLineParser.parseLine(headerLine).stream()
                .map(header -> header.toLowerCase(Locale.ROOT).replace("_", ""))
                .toList();
        Map<String, Integer> columnIndexes = new HashMap<>();
        for (int index = 0; index < headers.size(); index++) {
            columnIndexes.put(headers.get(index), index);
        }
        return columnIndexes;
    }

    private void validateRequiredHeaders(Map<String, Integer> columnIndexes) {
        for (String requiredHeader : REQUIRED_HEADERS) {
            if (!columnIndexes.containsKey(requiredHeader)) {
                throw badRequest("Falta el encabezado obligatorio: " + requiredHeader
                        + ". Encabezados válidos: " + String.join(",", IMPORT_HEADERS));
            }
        }
    }

    private Person parsePerson(int lineNumber, String line, Map<String, Integer> columnIndexes) {
        CsvRow row = new CsvRow(CsvLineParser.parseLine(line), columnIndexes, lineNumber);
        String role = row.field("role", true).toUpperCase(Locale.ROOT);
        String state = parseState(row.field("state", false));
        validateRoleAndState(role, state, lineNumber);
        return buildPerson(row, role, state);
    }

    private Person buildPerson(CsvRow row, String role, String state) {
        return Person.builder()
                .geographicCode(row.field("ubigeocode", true))
                .name(row.field("name", true))
                .lastName(row.field("lastname", true))
                .documentType(row.field("documenttype", true))
                .documentNumber(row.field("documentnumber", true))
                .phone(emptyToNull(row.field("phone", false)))
                .email(emptyToNull(row.field("email", false)))
                .role(role)
                .street(emptyToNull(row.field("street", false)))
                .password(parseCredential(row))
                .state(state)
                .build();
    }

    private String parseCredential(CsvRow row) {
        String password = firstNonBlank(
                row.field("password", false),
                row.field("contrasena", false),
                row.field("clave", false));
        return password == null ? DEFAULT_PASSWORD : password;
    }

    private String parseState(String stateValue) {
        if (stateValue == null || stateValue.isBlank()) {
            return ACTIVE_STATE;
        }
        return stateValue.toUpperCase(Locale.ROOT);
    }

    private void validateRoleAndState(String role, String state, int lineNumber) {
        boolean validRole = isValidRole(role);
        boolean validState = ACTIVE_STATE.equals(state) || INACTIVE_STATE.equals(state);
        if (!validRole || !validState) {
            throw badRequest("Datos inválidos en la línea " + lineNumber
                    + ". El rol debe ser ADM, VEN, ALM o CLI y el estado A o I");
        }
    }

    private boolean isValidRole(String role) {
        try {
            PersonRole.fromCode(role);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }

    private String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private record CsvRow(List<String> values, Map<String, Integer> columnIndexes, int lineNumber) {

        private String field(String headerName, boolean required) {
            Integer index = columnIndexes.get(headerName);
            if (index == null || index >= values.size()) {
                return missingField(headerName, required, lineNumber);
            }
            String value = values.get(index);
            if (required && (value == null || value.isBlank())) {
                return missingField(headerName, true, lineNumber);
            }
            return value == null ? null : value.trim();
        }

        private static String missingField(String headerName, boolean required, int lineNumber) {
            if (!required) {
                return null;
            }
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El campo " + headerName + " es obligatorio en la línea " + lineNumber);
        }
    }
}
