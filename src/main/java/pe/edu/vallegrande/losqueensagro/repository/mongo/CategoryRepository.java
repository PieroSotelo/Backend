package pe.edu.vallegrande.losqueensagro.repository.mongo;

import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import pe.edu.vallegrande.losqueensagro.model.Category;
import reactor.core.publisher.Flux;

public interface CategoryRepository extends ReactiveMongoRepository<Category, String> {
    Flux<Category> findByState(String state);
}
