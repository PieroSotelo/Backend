package pe.edu.vallegrande.losQueensAgro.rest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.vallegrande.losQueensAgro.model.Supplier;
import pe.edu.vallegrande.losQueensAgro.service.SupplierService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/suppliers")
@RequiredArgsConstructor
public class SupplierController {

    private final SupplierService supplierService;

    @GetMapping
    public Flux<Supplier> listAll() {
        return supplierService.findAll();
    }

    @GetMapping("/state/{state}")
    public Flux<Supplier> listByState(@PathVariable String state) {
        return supplierService.findByState(state);
    }

    @GetMapping("/{id}")
    public Mono<Supplier> getById(@PathVariable String id) {
        return supplierService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Supplier> create(@Valid @RequestBody Supplier supplier) {
        return supplierService.create(supplier);
    }

    @PutMapping("/{id}")
    public Mono<Supplier> update(@PathVariable String id, @Valid @RequestBody Supplier supplier) {
        return supplierService.update(id, supplier);
    }

    @PatchMapping("/{id}/delete")
    public Mono<Supplier> delete(@PathVariable String id) {
        return supplierService.delete(id);
    }

    @PatchMapping("/{id}/restore")
    public Mono<Supplier> restore(@PathVariable String id) {
        return supplierService.restore(id);
    }
}