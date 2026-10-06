package pe.edu.vallegrande.losQueensAgro.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losQueensAgro.model.Category;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.CategoryRepository;
import pe.edu.vallegrande.losQueensAgro.service.CategoryService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private static final String ACTIVE = "A";
    private static final String INACTIVE = "I";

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
        return findById(id).flatMap(existing -> {
            existing.setState(INACTIVE);
            existing.setDeletedDate(LocalDateTime.now());
            return categoryRepository.save(existing);
        });
    }

    @Override
    public Mono<Category> restore(String id) {
        return findById(id).flatMap(existing -> {
            existing.setState(ACTIVE);
            existing.setRestoredDate(LocalDateTime.now());
            return categoryRepository.save(existing);
        });
    }
}
