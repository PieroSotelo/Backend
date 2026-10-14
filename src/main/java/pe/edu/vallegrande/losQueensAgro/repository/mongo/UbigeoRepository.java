package pe.edu.vallegrande.losQueensAgro.repository.mongo;

import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import pe.edu.vallegrande.losQueensAgro.model.Ubigeo;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface UbigeoRepository extends ReactiveMongoRepository<Ubigeo, String> {
    Mono<Ubigeo> findByCode(String code);
    Mono<Boolean> existsByCode(String code);
    Mono<Boolean> existsByCodeAndIdNot(String code, String id);
    Flux<Ubigeo> findByState(String state);
}
