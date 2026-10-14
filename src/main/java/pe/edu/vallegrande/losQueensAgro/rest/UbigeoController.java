package pe.edu.vallegrande.losQueensAgro.rest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losQueensAgro.model.Ubigeo;
import pe.edu.vallegrande.losQueensAgro.service.UbigeoService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/api/ubigeo")
@Tag(name = "ubigeo-controller", description = "Endpoints de consulta de ubigeos")
@RequiredArgsConstructor
public class UbigeoController {

    private final UbigeoService ubigeoService;

    @GetMapping
    @Operation(summary = "Get All Ubigeo")
    public Flux<Ubigeo> findAll() {
        return ubigeoService.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get Ubigeo By ID")
    public Mono<Ubigeo> findById(@PathVariable String id) {
        return ubigeoService.findById(id)
                .switchIfEmpty(notFound("Ubigeo no encontrado"));
    }

    @GetMapping("/code/{code}")
    @Operation(summary = "Get Ubigeo By Code")
    public Mono<Ubigeo> findByCode(@PathVariable String code) {
        return ubigeoService.findByCode(code)
                .switchIfEmpty(notFound("Ubigeo no encontrado"));
    }

    @GetMapping("/state/{state}")
    @Operation(summary = "Get Ubigeo By State")
    public Flux<Ubigeo> findByState(@PathVariable String state) {
        return ubigeoService.findByState(state);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create Ubigeo")
    public Mono<Ubigeo> create(@Valid @RequestBody Ubigeo ubigeo) {
        return ubigeoService.create(ubigeo);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update Ubigeo")
    public Mono<Ubigeo> update(@PathVariable String id, @Valid @RequestBody Ubigeo ubigeo) {
        return ubigeoService.update(id, ubigeo);
    }

    @PatchMapping("/{id}/delete")
    @Operation(summary = "Logical Delete Ubigeo")
    public Mono<Ubigeo> delete(@PathVariable String id) {
        return ubigeoService.delete(id);
    }

    @PatchMapping("/{id}/restore")
    @Operation(summary = "Logical Restore Ubigeo")
    public Mono<Ubigeo> restore(@PathVariable String id) {
        return ubigeoService.restore(id);
    }

    private <T> Mono<T> notFound(String message) {
        return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, message));
    }
}
