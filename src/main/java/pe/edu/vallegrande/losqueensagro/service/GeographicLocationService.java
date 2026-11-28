package pe.edu.vallegrande.losqueensagro.service;

import org.springframework.http.codec.multipart.FilePart;
import pe.edu.vallegrande.losqueensagro.model.GeographicLocation;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface GeographicLocationService {
    Flux<GeographicLocation> findAll();
    Mono<GeographicLocation> findById(String id);
    Mono<GeographicLocation> findByCode(String code);
    Mono<GeographicLocation> create(GeographicLocation geographicLocation);
    Mono<GeographicLocation> update(String id, GeographicLocation geographicLocation);
    Mono<GeographicLocation> delete(String id);
    Mono<GeographicLocation> restore(String id);
    Flux<GeographicLocation> findByState(String state);

    Mono<String> importFromCsv(FilePart file);   // Importa ubigeos desde CSV
    Mono<String> exportToCsv();                   // Exporta ubigeos a CSV
    Mono<byte[]> exportToExcel();                 // Exporta ubigeos a Excel (.xlsx)
    Mono<byte[]> exportToPdf();                   // Exporta ubigeos a PDF (.pdf)
}
