package pe.edu.vallegrande.losQueensAgro.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losQueensAgro.model.Ubigeo;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.UbigeoRepository;
import pe.edu.vallegrande.losQueensAgro.service.UbigeoService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class UbigeoServiceImpl implements UbigeoService {

    private static final String ACTIVE = "A";
    private static final String INACTIVE = "I";

    private final UbigeoRepository ubigeoRepository;

    @Override
    public Flux<Ubigeo> findAll() {
        return ubigeoRepository.findAll();
    }

    @Override
    public Mono<Ubigeo> findById(String id) {
        return ubigeoRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Ubigeo no encontrado")));
    }

    @Override
    public Mono<Ubigeo> findByCode(String code) {
        return ubigeoRepository.findByCode(code);
    }

    @Override
    public Mono<Ubigeo> create(Ubigeo ubigeo) {
        String code = safeTrim(ubigeo.getCode());
        return checkDuplicate(ubigeoRepository.existsByCode(code),
                "Ya existe un ubigeo registrado con el código ingresado")
                .then(Mono.defer(() -> {
                    ubigeo.setCode(code);
                    ubigeo.setRegion(safeTrim(ubigeo.getRegion()));
                    ubigeo.setProvince(safeTrim(ubigeo.getProvince()));
                    ubigeo.setDistrict(safeTrim(ubigeo.getDistrict()));
                    ubigeo.setState(ACTIVE);
                    ubigeo.setCreatedDate(LocalDateTime.now());
                    return ubigeoRepository.save(ubigeo);
                }));
    }

    @Override
    public Mono<Ubigeo> update(String id, Ubigeo ubigeo) {
        String code = safeTrim(ubigeo.getCode());
        return findById(id)
                .flatMap(existing -> checkDuplicate(
                        ubigeoRepository.existsByCodeAndIdNot(code, id),
                        "Ya existe otro ubigeo registrado con el código ingresado")
                        .then(Mono.defer(() -> {
                            existing.setCode(code);
                            existing.setRegion(safeTrim(ubigeo.getRegion()));
                            existing.setProvince(safeTrim(ubigeo.getProvince()));
                            existing.setDistrict(safeTrim(ubigeo.getDistrict()));
                            existing.setUpdateDate(LocalDateTime.now());
                            return ubigeoRepository.save(existing);
                        })));
    }

    @Override
    public Mono<Ubigeo> delete(String id) {
        return findById(id)
                .flatMap(existing -> {
                    existing.setState(INACTIVE);
                    existing.setDeletedDate(LocalDateTime.now());
                    return ubigeoRepository.save(existing);
                });
    }

    @Override
    public Mono<Ubigeo> restore(String id) {
        return findById(id)
                .flatMap(existing -> {
                    existing.setState(ACTIVE);
                    existing.setRestoredDate(LocalDateTime.now());
                    return ubigeoRepository.save(existing);
                });
    }

    @Override
    public Flux<Ubigeo> findByState(String state) {
        return ubigeoRepository.findByState(state);
    }

    private Mono<Void> checkDuplicate(Mono<Boolean> existsMono, String errorMessage) {
        return existsMono.flatMap(exists -> {
            if (Boolean.TRUE.equals(exists)) {
                return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, errorMessage));
            }
            return Mono.empty();
        });
    }

    private String safeTrim(String value) {
        return value == null ? null : value.trim();
    }
}
