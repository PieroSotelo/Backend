package pe.edu.vallegrande.losqueensagro.repository.mongo;

import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import pe.edu.vallegrande.losqueensagro.model.GeographicLocation;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface GeographicLocationRepository extends ReactiveMongoRepository<GeographicLocation, String> {
    Mono<GeographicLocation> findByCode(String code);
    Mono<Boolean> existsByCode(String code);
    Mono<Boolean> existsByCodeAndIdNot(String code, String id);
    Flux<GeographicLocation> findByState(String state);
}
