package pe.edu.vallegrande.losQueensAgro.service;

import pe.edu.vallegrande.losQueensAgro.model.Person;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface PersonService {
    Flux<Person> findAll();
    Flux<Person> findByState(String state);
    Mono<Person> findById(String id);
    Mono<Person> save(Person person);
    Mono<Person> update(String id, Person person);
    Mono<Person> delete(String id);
    Mono<Person> restore(String id);
    Mono<Integer> importBundledCsv();
    Mono<byte[]> exportExcel();
    Mono<byte[]> exportPdf();
}
