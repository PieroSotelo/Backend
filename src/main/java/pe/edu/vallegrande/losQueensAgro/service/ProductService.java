package pe.edu.vallegrande.losQueensAgro.service;

import pe.edu.vallegrande.losQueensAgro.model.Product;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ProductService {

    Flux<Product> findAll(); //Devuelve todos los productos
    Flux<Product> findByState(String state); //Devuelve los productos por estado
    Mono<Product> findById(String product); //Devuelve un producto por su ID
    Mono<Product> create(Product product); //Crea un nuevo producto
    Mono<Product> update(String id, Product product); //Actualiza un producto existente
    Mono<Product> delete(String id); //Elimina un producto por su ID
    Mono<Product> restore(String id); //Restaura un producto eliminado por su ID
    
}
