package pe.edu.vallegrande.losQueensAgro.repository;

import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import pe.edu.vallegrande.losQueensAgro.model.Supplier;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SupplierRepository extends ReactiveMongoRepository<Supplier, String> {

    Flux<Supplier> findByState(String state);

    Mono<Boolean> existsByRuc(String ruc);

    Mono<Boolean> existsByPhone(String phone);

    Mono<Boolean> existsByEmail(String email);

    Mono<Boolean> existsByCommercialName(String commercialName);

    Mono<Boolean> existsByRucAndIdNot(String ruc, String id);

    Mono<Boolean> existsByPhoneAndIdNot(String phone, String id);

    Mono<Boolean> existsByEmailAndIdNot(String email, String id);

    Mono<Boolean> existsByCommercialNameAndIdNot(String commercialName, String id);
}