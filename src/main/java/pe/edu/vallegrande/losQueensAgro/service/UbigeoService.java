package pe.edu.vallegrande.losQueensAgro.service;

import org.springframework.http.codec.multipart.FilePart;
import pe.edu.vallegrande.losQueensAgro.model.Ubigeo;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface UbigeoService {
    Flux<Ubigeo> findAll();
    Mono<Ubigeo> findById(String id);
    Mono<Ubigeo> findByCode(String code);
    Mono<Ubigeo> create(Ubigeo ubigeo);
    Mono<Ubigeo> update(String id, Ubigeo ubigeo);
    Mono<Ubigeo> delete(String id);
    Mono<Ubigeo> restore(String id);
    Flux<Ubigeo> findByState(String state);

    Mono<String> importFromCsv(FilePart file);   // Importa ubigeos desde CSV
    Mono<String> exportToCsv();                   // Exporta ubigeos a CSV
    Mono<byte[]> exportToExcel();                 // Exporta ubigeos a Excel (.xlsx)
    Mono<byte[]> exportToPdf();                   // Exporta ubigeos a PDF (.pdf)
}
