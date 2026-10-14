package pe.edu.vallegrande.losQueensAgro.service;

import pe.edu.vallegrande.losQueensAgro.model.Ubigeo;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface UbigeoService {
    Flux<Ubigeo> findAll();
    Mono<Ubigeo> findById(String id);
    Mono<Ubigeo> findByCode(String code);
    Mono<Ubigeo> create(Ubigeo ubigeo);
    Mono<Ubigeo> update(String id, Ubigeo ubigeo);
    Mono<Ubigeo> delete(String id);
    Mono<Ubigeo> restore(String id);
    Flux<Ubigeo> findByState(String state);
}
