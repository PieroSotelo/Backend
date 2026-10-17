package pe.edu.vallegrande.losQueensAgro.service;

import org.springframework.http.codec.multipart.FilePart;
import pe.edu.vallegrande.losQueensAgro.model.Supplier;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SupplierService {

    Flux<Supplier> findAll();

    Flux<Supplier> findByState(String state);

    Mono<Supplier> findById(String id);

    Mono<Supplier> create(Supplier supplier);

    Mono<Supplier> update(String id, Supplier supplier);

    Mono<Supplier> delete(String id);

    Mono<Supplier> restore(String id);

    Mono<Integer> importFromCsv(FilePart file);   // Importa proveedores desde un archivo CSV

    Mono<String> exportToCsv();                   // Exporta los proveedores almacenados a CSV

    Mono<byte[]> exportToExcel();                 // Exporta los proveedores a Excel (.xlsx)

    Mono<byte[]> exportToPdf();                   // Exporta los proveedores a PDF
}