package pe.edu.vallegrande.losqueensagro.service.impl;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import pe.edu.vallegrande.losqueensagro.model.Person;
import pe.edu.vallegrande.losqueensagro.repository.mongo.PersonRepository;
import pe.edu.vallegrande.losqueensagro.repository.mongo.GeographicLocationRepository;
import pe.edu.vallegrande.losqueensagro.service.PersonService;
import pe.edu.vallegrande.losqueensagro.service.support.CsvLineParser;
import pe.edu.vallegrande.losqueensagro.service.support.PersonCsvImportService;
import pe.edu.vallegrande.losqueensagro.service.support.PersonReportExporter;
import org.springframework.http.HttpStatus;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class PersonServiceImpl implements PersonService {

    private static final String ACTIVE_STATE = "A";
    private static final String INACTIVE_STATE = "I";
    private static final String ALL_STATES = "T";
    private static final String DEFAULT_PASSWORD = "123456";
    private static final String GEOGRAPHIC_LOCATION_CSV_HEADER = "code,region,province,district";
    private static final Map<String, String> STATE_ALIASES = Map.ofEntries(
            Map.entry("t", ALL_STATES),
            Map.entry("todos", ALL_STATES),
            Map.entry("all", ALL_STATES),
            Map.entry("todo", ALL_STATES),
            Map.entry("a", ACTIVE_STATE),
            Map.entry("activo", ACTIVE_STATE),
            Map.entry("activos", ACTIVE_STATE),
            Map.entry("i", INACTIVE_STATE),
            Map.entry("inactivo", INACTIVE_STATE),
            Map.entry("inactivos", INACTIVE_STATE));

    private final PersonRepository personRepository;
    private final GeographicLocationRepository geographicLocationRepository;
    private final PersonCsvImportService csvImportService;
    private final PersonReportExporter reportExporter;
    private final Mono<Set<String>> bundledGeographicCodes;

    public PersonServiceImpl(
            PersonRepository personRepository,
            GeographicLocationRepository geographicLocationRepository,
            PersonCsvImportService csvImportService,
            PersonReportExporter reportExporter) {
        this.personRepository = personRepository;
        this.geographicLocationRepository = geographicLocationRepository;
        this.csvImportService = csvImportService;
        this.reportExporter = reportExporter;
        this.bundledGeographicCodes = Mono.fromCallable(this::readBundledGeographicCodes)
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
        if (ALL_STATES.equals(normalizedState)) {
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
        Person normalizedPerson = normalizePersonForCreate(person);
        return validateGeographicCode(normalizedPerson.getGeographicCode())
                .then(validateUniques(normalizedPerson.getEmail(), normalizedPerson.getDocumentNumber(),
                        normalizedPerson.getPhone(), null))
                .then(Mono.defer(() -> persistNewPerson(normalizedPerson)));
    }

    @Override
    public Mono<Person> update(String id, Person person) {
        PersonUpdateValues updateValues = normalizedUpdateValues(person);
        return personRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Persona no encontrada con id: " + id)))
                .flatMap(existing -> validatePersonUpdate(existing, person, updateValues, id));
    }

    private PersonUpdateValues normalizedUpdateValues(Person person) {
        return new PersonUpdateValues(
                safeTrim(person.getEmail()),
                safeTrim(person.getDocumentNumber()),
                safeTrim(person.getPhone()),
                safeTrim(person.getGeographicCode()));
    }

    private Mono<Person> validatePersonUpdate(
            Person existing,
            Person person,
            PersonUpdateValues values,
            String id) {
        return validateGeographicCode(values.geographicCode())
                .then(validateUniques(values.email(), values.documentNumber(), values.phone(), id))
                .then(Mono.defer(() -> applyPersonUpdate(existing, person, values)));
    }

    private Mono<Person> applyPersonUpdate(
            Person existing,
            Person person,
            PersonUpdateValues values) {
        existing.setGeographicCode(values.geographicCode());
        existing.setName(safeTrim(person.getName()));
        existing.setLastName(safeTrim(person.getLastName()));
        existing.setDocumentType(safeTrim(person.getDocumentType()));
        existing.setDocumentNumber(values.documentNumber());
        existing.setPhone(values.phone());
        existing.setEmail(values.email());
        existing.setRole(safeTrim(person.getRole()));
        existing.setStreet(safeTrim(person.getStreet()));
        updateOptionalPersonFields(existing, person);
        existing.setUpdateDate(LocalDateTime.now());
        return personRepository.save(existing);
    }

    private void updateOptionalPersonFields(Person existing, Person person) {
        if (person.getPassword() != null && !person.getPassword().isBlank()) {
            existing.setPassword(safeTrim(person.getPassword()));
        }
        if (person.getState() != null) {
            existing.setState(safeTrim(person.getState()));
        }
    }

    private record PersonUpdateValues(
            String email,
            String documentNumber,
            String phone,
            String geographicCode) {
    }

    @Override
    public Mono<Person> delete(String id) {
        return personRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Persona no encontrada con id: " + id)))
                .flatMap(person -> {
                    person.setState(INACTIVE_STATE);
                    person.setDeletedDate(LocalDateTime.now());
                    return personRepository.save(person);
                })
                ;
    }

    @Override
    public Mono<Person> restore(String id) {
        return personRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Persona no encontrada con id: " + id)))
                .flatMap(person -> {
                    person.setState(ACTIVE_STATE);
                    person.setRestoredDate(LocalDateTime.now());
                    return personRepository.save(person);
                })
                ;
    }

    private Person normalizePersonForCreate(Person person) {
        person.setGeographicCode(safeTrim(person.getGeographicCode()));
        person.setEmail(safeTrim(person.getEmail()));
        person.setDocumentNumber(safeTrim(person.getDocumentNumber()));
        person.setPhone(safeTrim(person.getPhone()));
        person.setPassword(normalizeCreatePassword(person));
        person.setState(person.getState() == null ? ACTIVE_STATE : safeTrim(person.getState()));
        return person;
    }

    private String normalizeCreatePassword(Person person) {
        return person.getPassword() == null || person.getPassword().isBlank()
                ? DEFAULT_PASSWORD
                : safeTrim(person.getPassword());
    }

    private Mono<Person> persistNewPerson(Person person) {
        person.setCreatedDate(LocalDateTime.now());
        return personRepository.save(person);
    }

    @Override
    public Mono<Integer> importFromCsv(FilePart file) {
        return csvImportService.importFromCsv(file, this::save);
    }

    @Override
    public Mono<Integer> importBundledCsv() {
        return csvImportService.importBundledCsv(this::save);
    }

    private Set<String> readBundledGeographicCodes() throws IOException {
        byte[] content = readBundledCsvContent("csv/ubigeo.csv");
        List<String> lines = parseGeographicCodeLines(content);
        validateGeographicCodeHeader(lines);
        return extractGeographicCodes(lines);
    }

    private byte[] readBundledCsvContent(String resourcePath) throws IOException {
        ClassPathResource resource = new ClassPathResource(resourcePath);
        if (resource.exists()) {
            try (var input = resource.getInputStream()) {
                return input.readAllBytes();
            }
        }
        java.io.File file = new java.io.File(resourcePath);
        if (!file.exists()) {
            throw new IOException("No se encontró el archivo " + resourcePath);
        }
        return java.nio.file.Files.readAllBytes(file.toPath());
    }

    private List<String> parseGeographicCodeLines(byte[] content) {
        return new String(content, StandardCharsets.UTF_8).lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();
    }

    private void validateGeographicCodeHeader(List<String> lines) throws IOException {
        if (lines.isEmpty() || !GEOGRAPHIC_LOCATION_CSV_HEADER.equalsIgnoreCase(lines.getFirst())) {
            throw new IOException("El encabezado de csv/ubigeo.csv no es válido");
        }
    }

    private Set<String> extractGeographicCodes(List<String> lines) throws IOException {
        Set<String> codes = new HashSet<>();
        for (int i = 1; i < lines.size(); i++) {
            List<String> values = CsvLineParser.parseLine(lines.get(i));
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
                .flatMap(people -> Mono.fromCallable(() -> reportExporter.toExcel(people))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    @Override
    public Mono<byte[]> exportPdf() {
        return exportPdf("T");
    }

    @Override
    public Mono<byte[]> exportPdf(String state) {
        return peopleForExport(state)
                .collectList()
                .flatMap(people -> Mono.fromCallable(() -> reportExporter.toPdf(people))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private Flux<Person> peopleForExport(String state) {
        String normalizedState = normalizeExportState(state);
        return ALL_STATES.equals(normalizedState)
                ? personRepository.findAll()
                : personRepository.findByState(normalizedState);
    }

    private String normalizeExportState(String state) {
        String normalizedState = normalizeState(state);
        if (!ALL_STATES.equals(normalizedState)
                && !ACTIVE_STATE.equals(normalizedState)
                && !INACTIVE_STATE.equals(normalizedState)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El estado debe ser T (todos), A (activos) o I (inactivos)");
        }
        return normalizedState;
    }

    private Mono<Void> validateUniques(String email, String docNum, String phone, String currentId) {
        Mono<Void> emailCheck = email == null ? Mono.empty() : personRepository.findByEmail(email)
                .filter(p -> currentId == null || !p.getId().equals(currentId))
                .flatMap(p -> Mono.error(new ResponseStatusException(
                        HttpStatus.CONFLICT, "El correo electrónico ya está registrado")));

        Mono<Void> docCheck = docNum == null ? Mono.empty() : personRepository.findByDocumentNumber(docNum)
                .filter(p -> currentId == null || !p.getId().equals(currentId))
                .flatMap(p -> Mono.error(new ResponseStatusException(
                        HttpStatus.CONFLICT, "El número de documento ya está registrado")));

        Mono<Void> phoneCheck = phone == null ? Mono.empty() : personRepository.findByPhone(phone)
                .filter(p -> currentId == null || !p.getId().equals(currentId))
                .flatMap(p -> Mono.error(new ResponseStatusException(
                        HttpStatus.CONFLICT, "El número de teléfono ya está registrado")));

        return Mono.when(emailCheck, docCheck, phoneCheck);
    }

    private Mono<Void> validateGeographicCode(String geographicCode) {
        if (geographicCode == null || geographicCode.isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El código de ubigeo es obligatorio"));
        }

        return geographicLocationRepository.findByCode(geographicCode)
                .hasElement()
                .flatMap(existsInDatabase -> {
                    if (existsInDatabase) {
                        return Mono.empty();
                    }
                    return                     bundledGeographicCodes.flatMap(codes -> codes.contains(geographicCode)
                            ? Mono.empty()
                            : Mono.error(new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST, "El código de ubigeo no existe")));
                });
    }

    private String normalizeState(String state) {
        if (state == null) {
            return ALL_STATES;
        }
        String normalized = state.trim().toLowerCase(Locale.ROOT);
        return STATE_ALIASES.getOrDefault(normalized, state.trim().toUpperCase(Locale.ROOT));
    }

    private String safeTrim(String str) {
        return str == null ? null : str.trim();
    }
}
