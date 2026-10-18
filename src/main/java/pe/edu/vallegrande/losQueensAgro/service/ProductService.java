package pe.edu.vallegrande.losQueensAgro.service;

import pe.edu.vallegrande.losQueensAgro.model.Product;
import org.springframework.http.codec.multipart.FilePart;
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
    Mono<Integer> importFromCsv(FilePart file); // Importa productos desde un archivo CSV
    Mono<String> exportToCsv(); // Exporta todos los productos almacenados a CSV
    Mono<String> exportToCsv(String state); // Exporta productos filtrados por estado
    Mono<byte[]> exportToExcel(String state); // Exporta productos a Excel
    Mono<byte[]> exportToPdf(String state); // Exporta productos a PDF
    
}
