package pe.edu.vallegrande.losQueensAgro.repository.mongo;

import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import pe.edu.vallegrande.losQueensAgro.model.Person;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface PersonRepository extends ReactiveMongoRepository<Person, String> {
    Flux<Person> findByState(String state);
    Mono<Person> findByEmail(String email);
    Mono<Person> findByPhone(String phone);
    Mono<Person> findByDocumentNumber(String documentNumber);
}
