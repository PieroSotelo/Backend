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
        List<String> lines = content.lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();

        if (lines.isEmpty() || !CSV_HEADER.equalsIgnoreCase(lines.getFirst())) {
            return Flux.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El encabezado debe ser: " + CSV_HEADER));
        }

        return Flux.fromIterable(lines.subList(1, lines.size()))
                .index()
                .map(entry -> parseCategory(entry.getT1().intValue() + 2, entry.getT2()));
    }

    private Category parseCategory(int lineNumber, String line) {
        String[] values = line.split(",", -1);
        if (values.length != 4) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La línea " + lineNumber + " debe contener 4 columnas");
        }
        if (values[0].isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El campo id es obligatorio en la línea " + lineNumber);
        }
        if (values[1].isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El campo name es obligatorio en la línea " + lineNumber);
        }

        return Category.builder()
                .id(values[0].trim())
                .name(values[1].trim())
                .description(values[2].trim())
                .state(values[3].isBlank() ? ACTIVE : values[3].trim())
                .createdDate(LocalDateTime.now())
                .build();
    }
}
