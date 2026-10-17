package pe.edu.vallegrande.losQueensAgro.service.impl;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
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
import pe.edu.vallegrande.losQueensAgro.model.Person;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.PersonRepository;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.UbigeoRepository;
import pe.edu.vallegrande.losQueensAgro.service.PersonService;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
public class PersonServiceImpl implements PersonService {

    private static final int MIN_IMPORT_RECORDS = 10;
    private static final List<String> VALID_ROLES = List.of("ADMI", "VEN", "ALM", "CLI");
    private static final List<String> IMPORT_HEADERS = List.of(
            "ubigeoCode", "name", "lastName", "documentType", "documentNumber",
            "phone", "email", "role", "street", "state");
    private static final String[] EXPORT_HEADERS = {
            "ID", "Ubigeo", "Nombre", "Apellido", "Tipo de documento", "Número de documento",
            "Teléfono", "Correo", "Rol", "Dirección", "Estado", "Fecha de creación"
    };

    private final PersonRepository personRepository;
    private final UbigeoRepository ubigeoRepository;

    public PersonServiceImpl(PersonRepository personRepository, UbigeoRepository ubigeoRepository) {
        this.personRepository = personRepository;
        this.ubigeoRepository = ubigeoRepository;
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
    public Mono<Integer> importBundledCsv() {
        return Mono.fromCallable(this::readBundledCsv)
                .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .flatMap(this::importCsvBytes);
    }

    private byte[] readBundledCsv() throws IOException {
        ClassPathResource resource = new ClassPathResource("csv/person.csv");
        try (var input = resource.getInputStream()) {
            return input.readAllBytes();
        }
    }

    private Mono<Integer> importCsvBytes(byte[] bytes) {
        return Mono.fromCallable(() -> parseCsv(bytes))
                .subscribeOn(reactor.core.scheduler.Schedulers.boundedElastic())
                .flatMapMany(Flux::fromIterable)
                .concatMap(this::save)
                .count()
                .map(Math::toIntExact);
    }

    @Override
    public Mono<byte[]> exportExcel() {
        return personRepository.findAll()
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
                            row.createCell(0).setCellValue(text(person.getId()));
                            row.createCell(1).setCellValue(text(person.getUbigeoCode()));
                            row.createCell(2).setCellValue(text(person.getName()));
                            row.createCell(3).setCellValue(text(person.getLastName()));
                            row.createCell(4).setCellValue(text(person.getDocumentType()));
                            row.createCell(5).setCellValue(text(person.getDocumentNumber()));
                            row.createCell(6).setCellValue(text(person.getPhone()));
                            row.createCell(7).setCellValue(text(person.getEmail()));
                            row.createCell(8).setCellValue(text(person.getRole()));
                            row.createCell(9).setCellValue(text(person.getStreet()));
                            row.createCell(10).setCellValue(text(person.getState()));
                            row.createCell(11).setCellValue(person.getCreatedDate() == null ? ""
                                    : person.getCreatedDate().format(
                                            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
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
        return personRepository.findAll()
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

    private String buildPersonReportHtml(List<Person> people) throws IOException {
        String template = new ClassPathResource("template/person.html")
                .getContentAsString(StandardCharsets.UTF_8);
        StringBuilder rows = new StringBuilder();
        for (Person person : people) {
            rows.append("<tr>")
                    .append("<td>").append(escapeHtml(text(person.getName()))).append("</td>")
                    .append("<td>").append(escapeHtml(text(person.getLastName()))).append("</td>")
                    .append("<td>").append(escapeHtml(text(person.getDocumentType()))).append(" ")
                    .append(escapeHtml(text(person.getDocumentNumber()))).append("</td>")
                    .append("<td>").append(escapeHtml(text(person.getRole()))).append("</td>")
                    .append("<td class=\"")
                    .append("I".equalsIgnoreCase(person.getState()) ? "estado-inactivo" : "estado-activo")
                    .append("\">")
                    .append("I".equalsIgnoreCase(person.getState()) ? "INACTIVO" : "ACTIVO")
                    .append("</td>")
                    .append("</tr>");
        }
        return template
                .replace("{{generatedAt}}", escapeHtml(LocalDateTime.now().format(
                        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))))
                .replace("{{total}}", Integer.toString(people.size()))
                .replace("{{rows}}", rows.toString());
    }

    private String escapeHtml(String value) {
        return text(value).replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private List<Person> parseCsv(byte[] bytes) throws Exception {
        String content = new String(bytes, StandardCharsets.UTF_8);
        if (!content.isEmpty() && content.charAt(0) == '\uFEFF') {
            content = content.substring(1);
        }
        try (CSVParser parser = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setTrim(true)
                .setIgnoreEmptyLines(true)
                .build()
                .parse(new StringReader(content))) {
            List<String> headers = parser.getHeaderNames().stream()
                    .map(header -> header.toLowerCase(Locale.ROOT))
                    .toList();
            List<String> expected = IMPORT_HEADERS.stream()
                    .map(header -> header.toLowerCase(Locale.ROOT))
                    .toList();
            if (!expected.equals(headers)) {
                throw badRequest("Los encabezados CSV deben ser, en este orden: " + IMPORT_HEADERS);
            }

            List<Person> people = new ArrayList<>();
            for (var record : parser) {
                List<String> values = IMPORT_HEADERS.stream().map(record::get).toList();
                String state = values.get(9).isBlank() ? "A" : values.get(9).trim().toUpperCase(Locale.ROOT);
                String role = values.get(7).trim().toUpperCase(Locale.ROOT);
                if (values.get(0).isBlank() || values.get(1).isBlank() || values.get(2).isBlank()
                        || values.get(3).isBlank() || values.get(4).isBlank()
                        || !VALID_ROLES.contains(role)
                        || (!state.equals("A") && !state.equals("I"))) {
                    throw badRequest("Datos inválidos en la fila " + (record.getRecordNumber() + 1)
                            + ". El rol debe ser ADMI, VEN, ALM o CLI y el estado A o I");
                }
                people.add(Person.builder()
                        .ubigeoCode(values.get(0).trim())
                        .name(values.get(1).trim())
                        .lastName(values.get(2).trim())
                        .documentType(values.get(3).trim())
                        .documentNumber(values.get(4).trim())
                        .phone(emptyToNull(values.get(5)))
                        .email(emptyToNull(values.get(6)))
                        .role(role)
                        .street(emptyToNull(values.get(8)))
                        .state(state)
                        .build());
            }
            if (people.size() < MIN_IMPORT_RECORDS) {
                throw badRequest("El archivo debe contener al menos " + MIN_IMPORT_RECORDS + " personas");
            }
            return people;
        }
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
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "El código de ubigeo no existe")))
                .then();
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
