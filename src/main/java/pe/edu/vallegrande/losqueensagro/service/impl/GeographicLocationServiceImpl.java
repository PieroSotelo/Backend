package pe.edu.vallegrande.losqueensagro.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losqueensagro.model.GeographicLocation;
import pe.edu.vallegrande.losqueensagro.repository.mongo.GeographicLocationRepository;
import pe.edu.vallegrande.losqueensagro.service.GeographicLocationService;
import pe.edu.vallegrande.losqueensagro.service.support.GeographicLocationCsvImportService;
import pe.edu.vallegrande.losqueensagro.service.support.GeographicLocationReportExporter;
import pe.edu.vallegrande.losqueensagro.service.support.LifecycleTransitionSupport;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class GeographicLocationServiceImpl implements GeographicLocationService {

    private static final String ACTIVE = "A";
    private static final String INACTIVE = "I";

    private final GeographicLocationRepository geographicLocationRepository;
    private final GeographicLocationCsvImportService csvImportService;
    private final GeographicLocationReportExporter reportExporter;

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
        return rejectDuplicate(
                geographicLocationRepository.existsByCode(code),
                "Ya existe un ubigeo registrado con el código ingresado")
                .then(Mono.defer(() -> persistCreatedLocation(geographicLocation, code)));
    }

    private Mono<GeographicLocation> persistCreatedLocation(
            GeographicLocation geographicLocation,
            String code) {
        geographicLocation.setCode(code);
        geographicLocation.setRegion(safeTrim(geographicLocation.getRegion()));
        geographicLocation.setProvince(safeTrim(geographicLocation.getProvince()));
        geographicLocation.setDistrict(safeTrim(geographicLocation.getDistrict()));
        geographicLocation.setState(ACTIVE);
        geographicLocation.setCreatedDate(LocalDateTime.now());
        return geographicLocationRepository.save(geographicLocation);
    }

    @Override
    public Mono<GeographicLocation> update(
            String id,
            GeographicLocation geographicLocation) {
        String code = safeTrim(geographicLocation.getCode());
        return findById(id).flatMap(existing ->
                rejectDuplicate(
                        geographicLocationRepository.existsByCodeAndIdNot(code, id),
                        "Ya existe otro ubigeo registrado con el código ingresado")
                        .then(Mono.defer(() ->
                                persistUpdatedLocation(existing, geographicLocation, code))));
    }

    private Mono<GeographicLocation> persistUpdatedLocation(
            GeographicLocation existing,
            GeographicLocation geographicLocation,
            String code) {
        existing.setCode(code);
        existing.setRegion(safeTrim(geographicLocation.getRegion()));
        existing.setProvince(safeTrim(geographicLocation.getProvince()));
        existing.setDistrict(safeTrim(geographicLocation.getDistrict()));
        existing.setUpdateDate(LocalDateTime.now());
        return geographicLocationRepository.save(existing);
    }

    @Override
    public Mono<GeographicLocation> delete(String id) {
        return LifecycleTransitionSupport.deactivate(
                findById(id),
                location -> location.setState(INACTIVE),
                location -> location.setDeletedDate(LocalDateTime.now()),
                geographicLocationRepository::save);
    }

    @Override
    public Mono<GeographicLocation> restore(String id) {
        return LifecycleTransitionSupport.restore(
                findById(id),
                location -> location.setState(ACTIVE),
                location -> location.setRestoredDate(LocalDateTime.now()),
                geographicLocationRepository::save);
    }

    @Override
    public Flux<GeographicLocation> findByState(String state) {
        return geographicLocationRepository.findByState(state);
    }

    @Override
    public Mono<String> importFromCsv(FilePart file) {
        return csvImportService.importLocations(file);
    }

    @Override
    public Mono<String> exportToCsv() {
        return reportExporter.exportToCsv();
    }

    @Override
    public Mono<byte[]> exportToExcel() {
        return reportExporter.exportToExcel();
    }

    @Override
    public Mono<byte[]> exportToPdf() {
        return reportExporter.exportToPdf();
    }

    private Mono<Void> rejectDuplicate(Mono<Boolean> existsMono, String message) {
        return existsMono.flatMap(exists -> Boolean.TRUE.equals(exists)
                ? Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, message))
                : Mono.empty());
    }

    private String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}
