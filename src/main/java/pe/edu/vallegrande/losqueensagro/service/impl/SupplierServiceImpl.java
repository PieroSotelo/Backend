package pe.edu.vallegrande.losqueensagro.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losqueensagro.model.Supplier;
import pe.edu.vallegrande.losqueensagro.repository.mongo.SupplierRepository;
import pe.edu.vallegrande.losqueensagro.repository.mongo.GeographicLocationRepository;
import pe.edu.vallegrande.losqueensagro.service.SupplierService;
import pe.edu.vallegrande.losqueensagro.service.support.LifecycleTransitionSupport;
import pe.edu.vallegrande.losqueensagro.service.support.CsvContentReader;
import pe.edu.vallegrande.losqueensagro.service.support.CsvLineParser;
import pe.edu.vallegrande.losqueensagro.service.support.SupplierReportExporter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SupplierServiceImpl implements SupplierService {

    private final SupplierRepository supplierRepository;
    private final GeographicLocationRepository geographicLocationRepository;
    private final SupplierReportExporter supplierReportExporter;

    private static final String ACTIVE   = "A";
    private static final String INACTIVE = "I";
    private static final String ALL_STATES = "T";

    private static final String CSV_HEADER = "commercial_name,ruc,phone,email,address,ubigeo_code,state";
    private static final String CSV_HEADER_LEGACY = "commercial_name,ruc,phone,email,address,ubigeo_code";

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
        String geographicCode = safeTrim(supplier.getGeographicCode());

        return validateGeographicCode(geographicCode)
                .then(validateDuplicatesForCreate(supplier))
                .then(Mono.defer(() -> {
                    supplier.setGeographicCode(geographicCode);
                    if (supplier.getState() == null || supplier.getState().isBlank()) {
                        supplier.setState(ACTIVE);
                    }
                    supplier.setCreatedDate(LocalDateTime.now());
                    return supplierRepository.save(supplier);
                }));
    }

    @Override
    public Mono<Supplier> update(String id, Supplier supplier) {
        String geographicCode = safeTrim(supplier.getGeographicCode());

        return findById(id)
                .flatMap(existing -> validateGeographicCode(geographicCode)
                        .then(validateDuplicatesForUpdate(id, supplier))
                        .then(Mono.defer(() -> {
                            existing.setCommercialName(supplier.getCommercialName());
                            existing.setPhone(supplier.getPhone());
                            existing.setEmail(supplier.getEmail());
                            existing.setGeographicCode(geographicCode);
                            existing.setRuc(supplier.getRuc());
                            existing.setAddress(supplier.getAddress());
                            existing.setUpdateDate(LocalDateTime.now());
                            return supplierRepository.save(existing);
                        })));
    }

    @Override
    public Mono<Supplier> delete(String id) {
        return LifecycleTransitionSupport.deactivate(
                findById(id),
                existing -> existing.setState(INACTIVE),
                existing -> existing.setDeletedDate(LocalDateTime.now()),
                supplierRepository::save);
    }

    @Override
    public Mono<Supplier> restore(String id) {
        return LifecycleTransitionSupport.restore(
                findById(id),
                existing -> existing.setState(ACTIVE),
                existing -> existing.setRestoredDate(LocalDateTime.now()),
                supplierRepository::save);
    }

    @Override
    public Mono<Integer> importFromCsv(FilePart file) {
        return CsvContentReader.read(file)
                .flatMapMany(this::parseSuppliers)
                .concatMap(this::create)
                .count()
                .map(Math::toIntExact);
    }

    @Override
    public Mono<String> exportToCsv() {
        return exportToCsv(ALL_STATES);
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

    @Override
    public Mono<byte[]> exportToExcel() {
        return exportToExcel(ALL_STATES);
    }

    @Override
    public Mono<byte[]> exportToExcel(String state) {
        return suppliersForExport(state)
                .collectList()
                .flatMap(suppliers -> Mono.fromCallable(() -> supplierReportExporter.toExcel(suppliers))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    @Override
    public Mono<byte[]> exportToPdf() {
        return exportToPdf(ALL_STATES);
    }

    @Override
    public Mono<byte[]> exportToPdf(String state) {
        return suppliersForExport(state)
                .collectList()
                .flatMap(suppliers -> Mono.fromCallable(() -> supplierReportExporter.toPdf(suppliers))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private Flux<Supplier> suppliersForExport(String state) {
        String normalizedState = normalizeExportState(state);
        return ALL_STATES.equals(normalizedState)
                ? supplierRepository.findAll()
                : supplierRepository.findByState(normalizedState);
    }

    private String normalizeExportState(String state) {
        String normalized = state == null ? ALL_STATES : state.trim().toUpperCase();
        if (!ALL_STATES.equals(normalized) && !ACTIVE.equals(normalized) && !INACTIVE.equals(normalized)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El estado debe ser T (todos), A (activos) o I (inactivos)");
        }
        return normalized;
    }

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
        List<String> values = CsvLineParser.parseLine(line);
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
                    .geographicCode(required(values.get(5), "ubigeo_code", lineNumber))
                    .state(state)
                    .build();
        } catch (ResponseStatusException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datos inválidos en la línea " + lineNumber + ": " + e.getMessage(), e);
        }
    }

    private String required(String value, String field, int lineNumber) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El campo " + field + " es obligatorio en la linea " + lineNumber);
        }
        return value;
    }

    private String toCsvRow(Supplier supplier) {
        return String.join(",",
                csvValue(supplier.getCommercialName()),
                csvValue(supplier.getRuc()),
                csvValue(supplier.getPhone()),
                csvValue(supplier.getEmail()),
                csvValue(supplier.getAddress()),
                csvValue(supplier.getGeographicCode()),
                csvValue(supplier.getState()));
    }

    private String csvValue(Object value) {
        if (value == null) return "";
        String text = value.toString();
        if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }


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

    private Mono<Void> validateGeographicCode(String geographicCode) {
        if (geographicCode == null || geographicCode.isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El codigo de ubigeo es obligatorio"));
        }
        return geographicLocationRepository.findByCode(geographicCode)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "El codigo de ubigeo no existe")))
                .then();
    }

    private String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}