package pe.edu.vallegrande.losQueensAgro.service.impl;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.extern.slf4j.Slf4j;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import pe.edu.vallegrande.losQueensAgro.model.Person;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.PersonRepository;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.UbigeoRepository;
import pe.edu.vallegrande.losQueensAgro.service.PersonService;
import org.springframework.http.HttpStatus;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
public class PersonServiceImpl implements PersonService {

    private static final int MIN_IMPORT_RECORDS = 10;
    private static final List<String> VALID_ROLES = List.of("ADM", "VEN", "ALM", "CLI");
    private static final List<String> IMPORT_HEADERS = List.of(
            "ubigeoCode", "name", "lastName", "documentType", "documentNumber",
            "phone", "email", "role", "street", "password", "state");
    private static final String[] EXPORT_HEADERS = {
            "NOMBRE", "APELLIDO", "DOCUMENTO", "CORREO", "ROL", "ESTADO"
    };
    private static final String UBIGEO_CSV_HEADER = "code,region,province,district";

    private final PersonRepository personRepository;
    private final UbigeoRepository ubigeoRepository;
    private final Mono<Set<String>> bundledUbigeoCodes;

    public PersonServiceImpl(PersonRepository personRepository, UbigeoRepository ubigeoRepository) {
        this.personRepository = personRepository;
        this.ubigeoRepository = ubigeoRepository;
        this.bundledUbigeoCodes = Mono.fromCallable(this::readBundledUbigeoCodes)
                .subscribeOn(Schedulers.boundedElastic())
                .cache();
    }

    @Override
    public Flux<Person> findAll() {
        return personRepository.findAll();
    }

    @Override
    public Flux<Person> findByState(String state) {
        String normalizedState = normalizeState(state);
        if ("T".equals(normalizedState)) {
            return findAll();
        }
        return personRepository.findByState(normalizedState);
    }

    @Override
    public Mono<Person> findById(String id) {
        return personRepository.findById(id);
    }

    @Override
    public Mono<Person> save(Person person) {
        String email = safeTrim(person.getEmail());
        String docNum = safeTrim(person.getDocumentNumber());
        String phone = safeTrim(person.getPhone());

        String ubigeoCode = safeTrim(person.getUbigeoCode());

        return validateUbigeoCode(ubigeoCode)
                .then(validateUniques(email, docNum, phone, null))
                .then(Mono.defer(() -> {
                    person.setUbigeoCode(ubigeoCode);
                    person.setEmail(email);
                    person.setDocumentNumber(docNum);
                    person.setPhone(phone);
                    if (person.getPassword() != null && !person.getPassword().isBlank()) {
                        person.setPassword(safeTrim(person.getPassword()));
                    } else {
                        person.setPassword("123456");
                    }
                    person.setState(person.getState() == null ? "A" : safeTrim(person.getState()));
                    person.setCreatedDate(LocalDateTime.now());
                    return personRepository.save(person);
                }));
    }

    @Override
    public Mono<Person> update(String id, Person person) {
        String email = safeTrim(person.getEmail());
        String docNum = safeTrim(person.getDocumentNumber());
        String phone = safeTrim(person.getPhone());
        String ubigeoCode = safeTrim(person.getUbigeoCode());

        return personRepository.findById(id)
                .switchIfEmpty(Mono.error(new RuntimeException("Persona no encontrada con id: " + id)))
                .flatMap(existente -> validateUbigeoCode(ubigeoCode)
                        .then(validateUniques(email, docNum, phone, id))
                        .then(Mono.defer(() -> {
                            existente.setUbigeoCode(ubigeoCode);
                            existente.setName(safeTrim(person.getName()));
                            existente.setLastName(safeTrim(person.getLastName()));
                            existente.setDocumentType(safeTrim(person.getDocumentType()));
                            existente.setDocumentNumber(docNum);
                            existente.setPhone(phone);
                            existente.setEmail(email);
                            existente.setRole(safeTrim(person.getRole()));
                            existente.setStreet(safeTrim(person.getStreet()));
                            if (person.getPassword() != null && !person.getPassword().isBlank()) {
                                existente.setPassword(safeTrim(person.getPassword()));
                            }
                            if (person.getState() != null) {
                                existente.setState(safeTrim(person.getState()));
                            }
                            existente.setUpdateDate(LocalDateTime.now());

                            return personRepository.save(existente);
                        }))
                );
    }

    @Override
    public Mono<Person> delete(String id) {
        return personRepository.findById(id)
                .switchIfEmpty(Mono.error(new RuntimeException("Persona no encontrada con id: " + id)))
                .flatMap(person -> {
                    person.setState("I");
                    person.setDeletedDate(LocalDateTime.now());
                    return personRepository.save(person);
                })
                ;
    }

    @Override
    public Mono<Person> restore(String id) {
        return personRepository.findById(id)
                .switchIfEmpty(Mono.error(new RuntimeException("Persona no encontrada con id: " + id)))
                .flatMap(person -> {
                    person.setState("A");
                    person.setRestoredDate(LocalDateTime.now());
                    return personRepository.save(person);
                })
                ;
    }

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
                    sb.append(new String(bytes, StandardCharsets.UTF_8));
                    return sb;
                })
                .map(StringBuilder::toString)
                .flatMapMany(this::parsePersons)
                .concatMap(this::save)
                .count()
                .map(Math::toIntExact);
    }

    @Override
    public Mono<Integer> importBundledCsv() {
        return Mono.fromCallable(this::readBundledCsv)
                .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .map(bytes -> new String(bytes, StandardCharsets.UTF_8))
                .flatMapMany(this::parsePersons)
                .concatMap(this::save)
                .count()
                .map(Math::toIntExact);
    }

    private byte[] readBundledCsv() throws IOException {
        ClassPathResource resource = new ClassPathResource("csv/person.csv");
        if (!resource.exists()) {
            java.io.File file = new java.io.File("csv/person.csv");
            if (file.exists()) {
                return java.nio.file.Files.readAllBytes(file.toPath());
            }
        }
        try (var input = resource.getInputStream()) {
            return input.readAllBytes();
        }
    }

    private Set<String> readBundledUbigeoCodes() throws IOException {
        ClassPathResource resource = new ClassPathResource("csv/ubigeo.csv");
        byte[] content;
        if (!resource.exists()) {
            java.io.File file = new java.io.File("csv/ubigeo.csv");
            if (!file.exists()) {
                throw new IOException("No se encontró el archivo csv/ubigeo.csv");
            }
            content = java.nio.file.Files.readAllBytes(file.toPath());
        } else {
            try (var input = resource.getInputStream()) {
                content = input.readAllBytes();
            }
        }

        List<String> lines = new String(content, StandardCharsets.UTF_8).lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();
        if (lines.isEmpty() || !UBIGEO_CSV_HEADER.equalsIgnoreCase(lines.getFirst())) {
            throw new IOException("El encabezado de csv/ubigeo.csv no es válido");
        }

        Set<String> codes = new HashSet<>();
        for (int i = 1; i < lines.size(); i++) {
            List<String> values = parseCsvLine(lines.get(i));
            if (values.size() != 4 || !values.getFirst().matches("^\\d{6}$")) {
                throw new IOException("Código de ubigeo inválido en csv/ubigeo.csv, línea " + (i + 1));
            }
            codes.add(values.getFirst());
        }
        return Set.copyOf(codes);
    }

    @Override
    public Mono<byte[]> exportExcel() {
        return exportExcel("T");
    }

    @Override
    public Mono<byte[]> exportExcel(String state) {
        return peopleForExport(state)
                .collectList()
                .flatMap(people -> Mono.fromCallable(() -> {
                    try (XSSFWorkbook workbook = new XSSFWorkbook();
                         ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                        var sheet = workbook.createSheet("Personas");
                        var headerStyle = workbook.createCellStyle();
                        var font = workbook.createFont();
                        font.setBold(true);
                        font.setColor(IndexedColors.WHITE.getIndex());
                        headerStyle.setFont(font);
                        headerStyle.setFillForegroundColor(IndexedColors.DARK_GREEN.getIndex());
                        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                        headerStyle.setAlignment(HorizontalAlignment.CENTER);
                        headerStyle.setBorderBottom(BorderStyle.THIN);
                        Row header = sheet.createRow(0);
                        for (int column = 0; column < EXPORT_HEADERS.length; column++) {
                            var cell = header.createCell(column);
                            cell.setCellValue(EXPORT_HEADERS[column]);
                            cell.setCellStyle(headerStyle);
                        }
                        for (int index = 0; index < people.size(); index++) {
                            Person person = people.get(index);
                            Row row = sheet.createRow(index + 1);
                            row.createCell(0).setCellValue(text(person.getName()));
                            row.createCell(1).setCellValue(text(person.getLastName()));
                            row.createCell(2).setCellValue(text(person.getDocumentType()) + " "
                                    + text(person.getDocumentNumber()));
                            row.createCell(3).setCellValue(text(person.getEmail()));
                            row.createCell(4).setCellValue(text(person.getRole()));
                            row.createCell(5).setCellValue(
                                    "I".equalsIgnoreCase(person.getState()) ? "INACTIVO" : "ACTIVO");
                        }
                        for (int column = 0; column < EXPORT_HEADERS.length; column++) {
                            sheet.autoSizeColumn(column);
                        }
                        workbook.write(output);
                        return output.toByteArray();
                    }
                }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic()));
    }

    @Override
    public Mono<byte[]> exportPdf() {
        return exportPdf("T");
    }

    @Override
    public Mono<byte[]> exportPdf(String state) {
        return peopleForExport(state)
                .collectList()
                .flatMap(people -> Mono.fromCallable(() -> {
                    try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                        String html = buildPersonReportHtml(people);
                        new PdfRendererBuilder()
                                .useFastMode()
                                .withHtmlContent(html, null)
                                .toStream(output)
                                .run();
                        return output.toByteArray();
                    } catch (Exception exception) {
                        log.error("No se pudo generar el PDF de personas", exception);
                        throw exception;
                    }
                }).subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic()));
    }

    private Flux<Person> peopleForExport(String state) {
        String normalizedState = normalizeExportState(state);
        return "T".equals(normalizedState)
                ? personRepository.findAll()
                : personRepository.findByState(normalizedState);
    }

    private String normalizeExportState(String state) {
        String normalizedState = normalizeState(state);
        if (!"T".equals(normalizedState) && !"A".equals(normalizedState) && !"I".equals(normalizedState)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El estado debe ser T (todos), A (activos) o I (inactivos)");
        }
        return normalizedState;
    }

    private String buildPersonReportHtml(List<Person> people) throws IOException {
        String template = new ClassPathResource("template/person.html")
                .getContentAsString(StandardCharsets.UTF_8);
        StringBuilder rows = new StringBuilder();
        for (Person person : people) {
            rows.append("<tr>")
                    .append(tableCell(person.getName()))
                    .append(tableCell(person.getLastName()))
                    .append(tableCell(text(person.getDocumentType()) + " "
                            + text(person.getDocumentNumber())))
                    .append(tableCell(person.getEmail()))
                    .append(tableCell(person.getRole()))
                    .append(tableCellWithClass(
                            "I".equalsIgnoreCase(person.getState()) ? "INACTIVO" : "ACTIVO",
                            "I".equalsIgnoreCase(person.getState())
                                    ? "estado-inactivo" : "estado-activo"))
                    .append("</tr>");
        }
        return template
                .replace("{{generatedAt}}", escapeHtml(LocalDateTime.now().format(
                        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))))
                .replace("{{total}}", Integer.toString(people.size()))
                .replace("{{rows}}", rows.toString());
    }

    private String tableCell(String value) {
        return tableCellWithClass(text(value), "");
    }

    private String tableCellWithClass(String value, String cssClass) {
        return "<td" + (cssClass.isEmpty() ? "" : " class=\"" + cssClass + "\"") + ">"
                + escapeHtml(value) + "</td>";
    }

    private String escapeHtml(String value) {
        return text(value).replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private Flux<Person> parsePersons(String content) {
        if (content != null && !content.isEmpty() && content.charAt(0) == '\uFEFF') {
            content = content.substring(1);
        }
        List<String> lines = (content == null ? "" : content).lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();

        if (lines.isEmpty()) {
            return Flux.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El archivo CSV está vacío"));
        }

        String headerLine = lines.getFirst();
        List<String> headers = parseCsvLine(headerLine).stream()
                .map(h -> h.toLowerCase(Locale.ROOT).replace("_", ""))
                .toList();

        Map<String, Integer> colIndex = new HashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            colIndex.put(headers.get(i), i);
        }

        List<String> requiredHeaders = List.of("ubigeocode", "name", "lastname", "documenttype", "documentnumber", "role", "state");
        for (String req : requiredHeaders) {
            if (!colIndex.containsKey(req)) {
                return Flux.error(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Falta el encabezado obligatorio: " + req + ". Encabezados válidos: " + String.join(",", IMPORT_HEADERS)));
            }
        }

        List<Person> people = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            people.add(parsePerson(i + 1, lines.get(i), colIndex));
        }

        if (people.size() < MIN_IMPORT_RECORDS) {
            return Flux.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El archivo debe contener al menos " + MIN_IMPORT_RECORDS + " personas"));
        }

        return Flux.fromIterable(people);
    }

    private Person parsePerson(int lineNumber, String line, Map<String, Integer> colIndex) {
        List<String> values = parseCsvLine(line);

        String ubigeoCode = getField(values, colIndex, "ubigeocode", lineNumber, true);
        String name = getField(values, colIndex, "name", lineNumber, true);
        String lastName = getField(values, colIndex, "lastname", lineNumber, true);
        String documentType = getField(values, colIndex, "documenttype", lineNumber, true);
        String documentNumber = getField(values, colIndex, "documentnumber", lineNumber, true);
        String phone = getField(values, colIndex, "phone", lineNumber, false);
        String email = getField(values, colIndex, "email", lineNumber, false);
        String roleStr = getField(values, colIndex, "role", lineNumber, true);
        String role = roleStr != null ? roleStr.toUpperCase(Locale.ROOT) : "";
        String street = getField(values, colIndex, "street", lineNumber, false);

        String password = getField(values, colIndex, "password", lineNumber, false);
        if (password == null || password.isBlank()) {
            password = getField(values, colIndex, "contrasena", lineNumber, false);
        }
        if (password == null || password.isBlank()) {
            password = getField(values, colIndex, "clave", lineNumber, false);
        }
        if (password == null || password.isBlank()) {
            password = "123456";
        }

        String stateStr = getField(values, colIndex, "state", lineNumber, false);
        String state = (stateStr == null || stateStr.isBlank()) ? "A" : stateStr.toUpperCase(Locale.ROOT);

        if (!VALID_ROLES.contains(role) || (!state.equals("A") && !state.equals("I"))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datos inválidos en la línea " + lineNumber + ". El rol debe ser ADM, VEN, ALM o CLI y el estado A o I");
        }

        return Person.builder()
                .ubigeoCode(ubigeoCode)
                .name(name)
                .lastName(lastName)
                .documentType(documentType)
                .documentNumber(documentNumber)
                .phone(emptyToNull(phone))
                .email(emptyToNull(email))
                .role(role)
                .street(emptyToNull(street))
                .password(password.trim())
                .state(state)
                .build();
    }

    private String getField(List<String> values, Map<String, Integer> colIndex, String headerName, int lineNumber, boolean isRequired) {
        Integer idx = colIndex.get(headerName);
        if (idx == null || idx >= values.size()) {
            if (isRequired) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "El campo " + headerName + " es obligatorio en la línea " + lineNumber);
            }
            return null;
        }
        String val = values.get(idx);
        if (isRequired && (val == null || val.isBlank())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El campo " + headerName + " es obligatorio en la línea " + lineNumber);
        }
        return val != null ? val.trim() : null;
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

    private String text(String value) {
        return value == null ? "" : value;
    }

    private String emptyToNull(String value) {
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private Mono<Void> validateUniques(String email, String docNum, String phone, String currentId) {
        Mono<Void> emailCheck = email == null ? Mono.empty() : personRepository.findByEmail(email)
                .filter(p -> currentId == null || !p.getId().equals(currentId))
                .flatMap(p -> Mono.error(new RuntimeException("El correo electrónico ya está registrado")));

        Mono<Void> docCheck = docNum == null ? Mono.empty() : personRepository.findByDocumentNumber(docNum)
                .filter(p -> currentId == null || !p.getId().equals(currentId))
                .flatMap(p -> Mono.error(new RuntimeException("El número de documento ya está registrado")));

        Mono<Void> phoneCheck = phone == null ? Mono.empty() : personRepository.findByPhone(phone)
                .filter(p -> currentId == null || !p.getId().equals(currentId))
                .flatMap(p -> Mono.error(new RuntimeException("El número de teléfono ya está registrado")));

        return Mono.when(emailCheck, docCheck, phoneCheck);
    }

    private Mono<Void> validateUbigeoCode(String ubigeoCode) {
        if (ubigeoCode == null || ubigeoCode.isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El código de ubigeo es obligatorio"));
        }

        return ubigeoRepository.findByCode(ubigeoCode)
                .hasElement()
                .flatMap(existsInDatabase -> {
                    if (existsInDatabase) {
                        return Mono.empty();
                    }
                    return bundledUbigeoCodes.flatMap(codes -> codes.contains(ubigeoCode)
                            ? Mono.empty()
                            : Mono.error(new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST, "El código de ubigeo no existe")));
                });
    }

    private String normalizeState(String state) {
        if (state == null) return "T";
        switch (state.trim().toLowerCase()) {
            case "t": case "todos": case "all": case "todo": return "T";
            case "a": case "activo": case "activos": return "A";
            case "i": case "inactivo": case "inactivos": return "I";
            default: return state.trim().toUpperCase();
        }
    }

    private String safeTrim(String str) {
        return str == null ? null : str.trim();
    }
}
