package pe.edu.vallegrande.losqueensagro.service.support;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import pe.edu.vallegrande.losqueensagro.model.Person;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import org.springframework.http.codec.multipart.FilePart;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.function.Function;

@Component
public class PersonCsvImportService {

    private final PersonCsvParser parser;

    public PersonCsvImportService(PersonCsvParser parser) {
        this.parser = parser;
    }

    public Mono<Integer> importFromCsv(FilePart file, Function<Person, Mono<Person>> savePerson) {
        return CsvContentReader.read(file)
                .flatMapMany(parser::parse)
                .concatMap(savePerson)
                .count()
                .map(Math::toIntExact);
    }

    public Mono<Integer> importBundledCsv(Function<Person, Mono<Person>> savePerson) {
        return Mono.fromCallable(this::readBundledCsv)
                .subscribeOn(Schedulers.boundedElastic())
                .map(bytes -> new String(bytes, StandardCharsets.UTF_8))
                .flatMapMany(parser::parse)
                .concatMap(savePerson)
                .count()
                .map(Math::toIntExact);
    }

    private byte[] readBundledCsv() throws IOException {
        ClassPathResource resource = new ClassPathResource("csv/person.csv");
        if (resource.exists()) {
            try (var input = resource.getInputStream()) {
                return input.readAllBytes();
            }
        }

        /*
         * The source-checkout fallback is necessary because CSV files are outside the
         * packaged application resources during direct execution from an IDE.
         */
        java.io.File file = new java.io.File("csv/person.csv");
        if (!file.exists()) {
            throw new IOException("No se encontró el archivo csv/person.csv");
        }
        return java.nio.file.Files.readAllBytes(file.toPath());
    }
}
