package pe.edu.vallegrande.losQueensAgro.service;

import pe.edu.vallegrande.losQueensAgro.model.Supplier;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SupplierService {

    Flux<Supplier> findAll();

    Flux<Supplier> findByState(String state);

    Mono<Supplier> findById(String id);

    Mono<Supplier> create(Supplier supplier);

    Mono<Supplier> update(String id, Supplier supplier);

    Mono<Supplier> delete(String id);

    Mono<Supplier> restore(String id);
}