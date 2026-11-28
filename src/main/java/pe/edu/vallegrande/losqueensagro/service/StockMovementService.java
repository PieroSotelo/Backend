package pe.edu.vallegrande.losqueensagro.service;

import pe.edu.vallegrande.losqueensagro.model.StockMovement;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface StockMovementService {
    Flux<StockMovement> findAll();
    Mono<StockMovement> findById(Integer id);
    Mono<StockMovement> save(StockMovement stockMovement);
    Mono<StockMovement> update(Integer id, StockMovement stockMovement);
}
