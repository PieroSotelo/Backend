package pe.edu.vallegrande.losQueensAgro.rest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.http.codec.multipart.FilePart;
import pe.edu.vallegrande.losQueensAgro.model.Category;
import pe.edu.vallegrande.losQueensAgro.service.CategoryService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public Flux<Category> listAll() {
        return categoryService.findAll();
    }

    @GetMapping("/state/{state}")
    public Flux<Category> listByState(@PathVariable String state) {
        return categoryService.findByState(state);
    }

    @GetMapping("/{id}")
    public Mono<Category> getById(@PathVariable String id) {
        return categoryService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Category> create(@Valid @RequestBody Category category) {
        return categoryService.create(category);
    }

    @PutMapping("/{id}")
    public Mono<Category> update(@PathVariable String id, @Valid @RequestBody Category category) {
        return categoryService.update(id, category);
    }

    @PatchMapping("/{id}/delete")
    public Mono<Category> delete(@PathVariable String id) {
        return categoryService.delete(id);
    }

    @PatchMapping("/{id}/restore")
    public Mono<Category> restore(@PathVariable String id) {
        return categoryService.restore(id);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<String> importFromCsv(@RequestPart("file") FilePart file) {
        return categoryService.importFromCsv(file)
                .map(count -> "Se importaron " + count + " categorías en MongoDB");
    }
}
