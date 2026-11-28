package pe.edu.vallegrande.losqueensagro.service;

import pe.edu.vallegrande.losqueensagro.model.Warehouse;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface WarehouseService {
    Flux<Warehouse> findAll();
    Flux<Warehouse> findByState(String state);
    Mono<Warehouse> findById(String id);
    Mono<Warehouse> create(Warehouse warehouse);
    Mono<Warehouse> update(String id, Warehouse warehouse);
    Mono<Warehouse> delete(String id);
    Mono<Warehouse> restore(String id);
}
