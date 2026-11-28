package pe.edu.vallegrande.losqueensagro.service;

import org.springframework.http.codec.multipart.FilePart;
import pe.edu.vallegrande.losqueensagro.model.Person;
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
    Mono<Integer> importFromCsv(FilePart file);
    Mono<Integer> importBundledCsv();
    Mono<byte[]> exportExcel();
    Mono<byte[]> exportExcel(String state);
    Mono<byte[]> exportPdf();
    Mono<byte[]> exportPdf(String state);
}
