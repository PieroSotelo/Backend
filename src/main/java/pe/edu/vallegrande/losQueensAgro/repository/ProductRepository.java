package pe.edu.vallegrande.losQueensAgro.repository;

import pe.edu.vallegrande.losQueensAgro.model.Product;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Flux;

public interface ProductRepository extends ReactiveMongoRepository<Product, String>{

    //Spring Data genera la implementación automática a partir del nombre del método
    Flux<Product> findByState(String state);    
}
