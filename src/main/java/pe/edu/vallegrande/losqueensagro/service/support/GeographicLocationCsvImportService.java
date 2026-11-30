package pe.edu.vallegrande.losqueensagro.service.support;

import lombok.RequiredArgsConstructor;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.stereotype.Component;
import pe.edu.vallegrande.losqueensagro.model.GeographicLocation;
import pe.edu.vallegrande.losqueensagro.repository.mongo.GeographicLocationRepository;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class GeographicLocationCsvImportService {

    private final GeographicLocationCsvParser parser;
    private final GeographicLocationRepository geographicLocationRepository;

    public Mono<String> importLocations(FilePart file) {
        return CsvContentReader.read(file)
                .flatMapMany(parser::parse)
                .concatMap(this::persistLocation)
                .collect(ImportCounters::new, ImportCounters::accept)
                .map(ImportCounters::toMessage);
    }

    private Mono<ImportCounters> persistLocation(GeographicLocation location) {
        return geographicLocationRepository.existsByCode(location.getCode())
                .flatMap(exists -> saveLocation(location, exists));
    }

    private Mono<ImportCounters> saveLocation(
            GeographicLocation location,
            boolean exists) {
        if (exists) {
            ImportCounters counters = new ImportCounters();
            counters.skip();
            return Mono.just(counters);
        }
        location.setCreatedDate(LocalDateTime.now());
        return geographicLocationRepository.save(location)
                .map(saved -> importedCounters());
    }

    private ImportCounters importedCounters() {
        ImportCounters counters = new ImportCounters();
        counters.importOne();
        return counters;
    }

    private static final class ImportCounters {
        private int imported;
        private int skipped;

        private void accept(ImportCounters counters) {
            imported += counters.imported;
            skipped += counters.skipped;
        }

        private void importOne() {
            imported++;
        }

        private void skip() {
            skipped++;
        }

        private String toMessage() {
            return "Se importaron " + imported + " ubigeos en MongoDB ("
                    + skipped + " omitidos por ya existir)";
        }
    }
}
