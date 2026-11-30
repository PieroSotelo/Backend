package pe.edu.vallegrande.losqueensagro.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losqueensagro.model.Warehouse;
import pe.edu.vallegrande.losqueensagro.repository.mongo.GeographicLocationRepository;
import pe.edu.vallegrande.losqueensagro.repository.mongo.WarehouseRepository;
import pe.edu.vallegrande.losqueensagro.service.WarehouseService;
import pe.edu.vallegrande.losqueensagro.service.support.LifecycleTransitionSupport;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class WarehouseServiceImpl implements WarehouseService {

    private static final String ACTIVE = "A";
    private static final String INACTIVE = "I";

    private final WarehouseRepository warehouseRepository;
    private final GeographicLocationRepository geographicLocationRepository;

    @Override
    public Flux<Warehouse> findAll() {
        return warehouseRepository.findAll();
    }

    @Override
    public Flux<Warehouse> findByState(String state) {
        validateState(state);
        return warehouseRepository.findByState(state);
    }

    @Override
    public Mono<Warehouse> findById(String id) {
        return warehouseRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Almacén no encontrado")));
    }

    @Override
    public Mono<Warehouse> create(Warehouse warehouse) {
        String name = safeTrim(warehouse.getName());
        String address = safeTrim(warehouse.getAddress());
        String geographicCode = safeTrim(warehouse.getGeographicCode());

        return validateGeographicCode(geographicCode)
                .then(checkDuplicate(warehouseRepository.existsByName(name),
                        "Ya existe un almacén registrado con el nombre ingresado"))
                .then(Mono.defer(() -> {
                    warehouse.setName(name);
                    warehouse.setAddress(address);
                    warehouse.setGeographicCode(geographicCode);
                    warehouse.setState(ACTIVE);
                    warehouse.setCreatedDate(LocalDateTime.now());
                    return warehouseRepository.save(warehouse);
                }));
    }

    @Override
    public Mono<Warehouse> update(String id, Warehouse warehouse) {
        String name = safeTrim(warehouse.getName());
        String address = safeTrim(warehouse.getAddress());
        String geographicCode = safeTrim(warehouse.getGeographicCode());

        return findById(id)
                .flatMap(existing -> validateGeographicCode(geographicCode)
                        .then(checkDuplicate(warehouseRepository.existsByNameAndIdNot(name, id),
                                "Ya existe otro almacén registrado con el nombre ingresado"))
                        .then(Mono.defer(() -> {
                            existing.setName(name);
                            existing.setAddress(address);
                            existing.setGeographicCode(geographicCode);
                            if (warehouse.getState() != null) {
                                validateState(warehouse.getState());
                                existing.setState(warehouse.getState());
                            }
                            existing.setUpdateDate(LocalDateTime.now());
                            return warehouseRepository.save(existing);
                        })));
    }

    @Override
    public Mono<Warehouse> delete(String id) {
        return LifecycleTransitionSupport.deactivate(
                findById(id),
                existing -> existing.setState(INACTIVE),
                existing -> existing.setDeletedDate(LocalDateTime.now()),
                warehouseRepository::save);
    }

    @Override
    public Mono<Warehouse> restore(String id) {
        return LifecycleTransitionSupport.restore(
                findById(id),
                existing -> existing.setState(ACTIVE),
                existing -> existing.setRestoredDate(LocalDateTime.now()),
                warehouseRepository::save);
    }

    private Mono<Void> validateGeographicCode(String geographicCode) {
        if (geographicCode == null || geographicCode.isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El código de ubigeo es obligatorio"));
        }

        return geographicLocationRepository.findByCode(geographicCode)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "El código de ubigeo no existe")))
                .then();
    }

    private Mono<Void> checkDuplicate(Mono<Boolean> existsMono, String message) {
        return existsMono.flatMap(exists -> Boolean.TRUE.equals(exists)
                ? Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, message))
                : Mono.empty());
    }

    private void validateState(String state) {
        if (state == null || !state.matches("[AI]")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El estado solo puede ser A o I");
        }
    }

    private String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}
