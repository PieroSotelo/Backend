package pe.edu.vallegrande.losqueensagro.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losqueensagro.model.Category;
import pe.edu.vallegrande.losqueensagro.repository.mongo.CategoryRepository;
import pe.edu.vallegrande.losqueensagro.service.CategoryService;
import pe.edu.vallegrande.losqueensagro.service.support.LifecycleTransitionSupport;
import pe.edu.vallegrande.losqueensagro.service.support.CsvContentReader;
import pe.edu.vallegrande.losqueensagro.service.support.CsvLineParser;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private static final String ACTIVE = "A";
    private static final String INACTIVE = "I";
    private static final String CSV_HEADER = "id,name,description,state";
    private static final int CSV_LINE_NUMBER_OFFSET = 2;
    private static final int CATEGORY_COLUMN_COUNT = 4;
    private static final int ID_COLUMN = 0;
    private static final int NAME_COLUMN = 1;
    private static final int DESCRIPTION_COLUMN = 2;
    private static final int STATE_COLUMN = 3;
    private static final int MIN_IMPORT_RECORDS = 10;

    private final CategoryRepository categoryRepository;

    @Override
    public Flux<Category> findAll() {
        return categoryRepository.findAll();
    }

    @Override
    public Flux<Category> findByState(String state) {
        return categoryRepository.findByState(state);
    }

    @Override
    public Mono<Category> findById(String id) {
        return categoryRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Categoría no encontrada")));
    }

    @Override
    public Mono<Category> create(Category category) {
        category.setState(ACTIVE);
        category.setCreatedDate(LocalDateTime.now());
        return categoryRepository.save(category);
    }

    @Override
    public Mono<Category> update(String id, Category category) {
        return findById(id).flatMap(existing -> {
            existing.setName(category.getName());
            existing.setDescription(category.getDescription());
            existing.setUpdateDate(LocalDateTime.now());
            return categoryRepository.save(existing);
        });
    }

    @Override
    public Mono<Category> delete(String id) {
        return LifecycleTransitionSupport.deactivate(
                findById(id),
                existing -> existing.setState(INACTIVE),
                existing -> existing.setDeletedDate(LocalDateTime.now()),
                categoryRepository::save);
    }

    @Override
    public Mono<Category> restore(String id) {
        return LifecycleTransitionSupport.restore(
                findById(id),
                existing -> existing.setState(ACTIVE),
                existing -> existing.setRestoredDate(LocalDateTime.now()),
                categoryRepository::save);
    }

    @Override
    public Mono<Integer> importFromCsv(org.springframework.http.codec.multipart.FilePart file) {
        return CsvContentReader.read(file)
                .flatMapMany(this::parseCategories)
                .concatMap(category -> categoryRepository.save(category))
                .count()
                .map(Math::toIntExact);
    }

    private Flux<Category> parseCategories(String content) {
        List<String> lines = normalizedLines(content);
        validateImport(lines);
        List<String> records = importRecords(lines);
        return toCategories(records);
    }

    private List<String> normalizedLines(String content) {
        if (content == null) {
            return List.of();
        }
        return content.lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();
    }

    private void validateImport(List<String> lines) {
        if (lines.isEmpty() || !CSV_HEADER.equalsIgnoreCase(lines.getFirst())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El encabezado debe ser: " + CSV_HEADER);
        }
    }

    private List<String> importRecords(List<String> lines) {
        List<String> records = lines.subList(1, lines.size());
        if (records.size() < MIN_IMPORT_RECORDS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El archivo debe contener al menos " + MIN_IMPORT_RECORDS + " categorías");
        }
        return records;
    }

    private Flux<Category> toCategories(List<String> records) {
        return Flux.fromIterable(records)
                .index()
                .map(entry -> parseCategory(
                        entry.getT1().intValue() + CSV_LINE_NUMBER_OFFSET,
                        entry.getT2()));
    }

    private Category parseCategory(int lineNumber, String line) {
        List<String> values = CsvLineParser.parseLine(line);
        validateColumnCount(values, lineNumber);
        String id = requiredValue(values, ID_COLUMN, "id", lineNumber);
        String name = requiredValue(values, NAME_COLUMN, "name", lineNumber);
        return Category.builder()
                .id(id)
                .name(name)
                .description(values.get(DESCRIPTION_COLUMN).trim())
                .state(values.get(STATE_COLUMN).isBlank()
                        ? ACTIVE
                        : values.get(STATE_COLUMN).trim())
                .createdDate(LocalDateTime.now())
                .build();
    }

    private void validateColumnCount(List<String> values, int lineNumber) {
        if (values.size() != CATEGORY_COLUMN_COUNT) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La línea " + lineNumber + " debe contener "
                            + CATEGORY_COLUMN_COUNT + " columnas");
        }
    }

    private String requiredValue(
            List<String> values,
            int column,
            String fieldName,
            int lineNumber) {
        String value = values.get(column);
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El campo " + fieldName + " es obligatorio en la línea " + lineNumber);
        }
        return value.trim();
    }
}
