package pe.edu.vallegrande.losQueensAgro.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losQueensAgro.model.Supplier;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.SupplierRepository;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.UbigeoRepository;
import pe.edu.vallegrande.losQueensAgro.service.SupplierService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SupplierServiceImpl implements SupplierService {

    private final SupplierRepository supplierRepository;
    private final UbigeoRepository ubigeoRepository;

    private static final String ACTIVE = "A";
    private static final String INACTIVE = "I";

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
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Proveedor no encontrado")));
    }

    @Override
    public Mono<Supplier> create(Supplier supplier) {
        String ubigeoCode = safeTrim(supplier.getUbigeoCode());

        return validateUbigeoCode(ubigeoCode)
                .then(validateDuplicatesForCreate(supplier))
                .then(Mono.defer(() -> {
                    supplier.setUbigeoCode(ubigeoCode);
                    supplier.setState(ACTIVE);
                    supplier.setCreatedDate(LocalDateTime.now());
                    return supplierRepository.save(supplier);
                }));
    }

    @Override
    public Mono<Supplier> update(String id, Supplier supplier) {
        String ubigeoCode = safeTrim(supplier.getUbigeoCode());

        return findById(id)
                .flatMap(existing -> validateUbigeoCode(ubigeoCode)
                        .then(validateDuplicatesForUpdate(id, supplier))
                        .then(Mono.defer(() -> {
                            existing.setCommercialName(supplier.getCommercialName());
                            existing.setPhone(supplier.getPhone());
                            existing.setEmail(supplier.getEmail());
                            existing.setUbigeoCode(ubigeoCode);
                            existing.setRuc(supplier.getRuc());
                            existing.setAddress(supplier.getAddress());
                            existing.setUpdateDate(LocalDateTime.now());
                            return supplierRepository.save(existing);
                        })));
    }

    @Override
    public Mono<Supplier> delete(String id) {
        return findById(id)
                .flatMap(existing -> {
                    existing.setState(INACTIVE);
                    existing.setDeletedDate(LocalDateTime.now());
                    return supplierRepository.save(existing);
                });
    }

    @Override
    public Mono<Supplier> restore(String id) {
        return findById(id)
                .flatMap(existing -> {
                    existing.setState(ACTIVE);
                    existing.setRestoredDate(LocalDateTime.now());
                    return supplierRepository.save(existing);
                });
    }

    private Mono<Void> validateDuplicatesForCreate(Supplier supplier) {
        return checkDuplicate(supplierRepository.existsByCommercialName(supplier.getCommercialName()),
                "Ya existe un proveedor registrado con el Nombre Comercial ingresado")
                .then(checkDuplicate(supplierRepository.existsByRuc(supplier.getRuc()),
                        "Ya existe un proveedor registrado con el RUC ingresado"))
                .then(checkDuplicate(supplierRepository.existsByPhone(supplier.getPhone()),
                        "Ya existe un proveedor registrado con el Telefono ingresado"))
                .then(checkDuplicate(supplierRepository.existsByEmail(supplier.getEmail()),
                        "Ya existe un proveedor registrado con el Correo ingresado"));
    }

    private Mono<Void> validateDuplicatesForUpdate(String id, Supplier supplier) {
        return checkDuplicate(supplierRepository.existsByCommercialNameAndIdNot(supplier.getCommercialName(), id),
                "Ya existe otro proveedor registrado con el Nombre Comercial ingresado")
                .then(checkDuplicate(supplierRepository.existsByRucAndIdNot(supplier.getRuc(), id),
                        "Ya existe otro proveedor registrado con el RUC ingresado"))
                .then(checkDuplicate(supplierRepository.existsByPhoneAndIdNot(supplier.getPhone(), id),
                        "Ya existe otro proveedor registrado con el Telefono ingresado"))
                .then(checkDuplicate(supplierRepository.existsByEmailAndIdNot(supplier.getEmail(), id),
                        "Ya existe otro proveedor registrado con el Correo ingresado"));
    }

    private Mono<Void> checkDuplicate(Mono<Boolean> existsMono, String errorMessage) {
        return existsMono.flatMap(exists -> {
            if (Boolean.TRUE.equals(exists)) {
                return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMessage));
            }
            return Mono.empty();
        });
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

    private String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}