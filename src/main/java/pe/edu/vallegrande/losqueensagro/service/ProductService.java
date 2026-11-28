package pe.edu.vallegrande.losqueensagro.service;

import pe.edu.vallegrande.losqueensagro.model.Product;
import org.springframework.http.codec.multipart.FilePart;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ProductService {

    Flux<Product> findAll();
    Flux<Product> findByState(String state);
    Mono<Product> findById(String product);
    Mono<Product> create(Product product);
    Mono<Product> update(String id, Product product);
    Mono<Product> delete(String id);
    Mono<Product> restore(String id);
    Mono<Integer> importFromCsv(FilePart file);
    Mono<String> exportToCsv();
    Mono<String> exportToCsv(String state);
    Mono<byte[]> exportToExcel(String state);
    Mono<byte[]> exportToPdf(String state);

}
