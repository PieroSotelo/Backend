package pe.edu.vallegrande.losqueensagro.service;

import org.springframework.http.codec.multipart.FilePart;
import pe.edu.vallegrande.losqueensagro.model.Supplier;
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

    Mono<Integer> importFromCsv(FilePart file);

    Mono<String> exportToCsv();

    Mono<String> exportToCsv(String state);

    Mono<byte[]> exportToExcel();

    Mono<byte[]> exportToExcel(String state);

    Mono<byte[]> exportToPdf();

    Mono<byte[]> exportToPdf(String state);
}
