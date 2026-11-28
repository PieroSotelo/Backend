package pe.edu.vallegrande.losqueensagro.service;

import pe.edu.vallegrande.losqueensagro.model.Category;
import org.springframework.http.codec.multipart.FilePart;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface CategoryService {
    Flux<Category> findAll();
    Flux<Category> findByState(String state);
    Mono<Category> findById(String id);
    Mono<Category> create(Category category);
    Mono<Category> update(String id, Category category);
    Mono<Category> delete(String id);
    Mono<Category> restore(String id);
    Mono<Integer> importFromCsv(FilePart file);
}
