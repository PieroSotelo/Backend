package pe.edu.vallegrande.losqueensagro.repository.mongo;

import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import pe.edu.vallegrande.losqueensagro.model.Warehouse;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface WarehouseRepository extends ReactiveMongoRepository<Warehouse, String> {
    Flux<Warehouse> findByState(String state);
    Mono<Boolean> existsByName(String name);
    Mono<Boolean> existsByNameAndIdNot(String name, String id);
}
