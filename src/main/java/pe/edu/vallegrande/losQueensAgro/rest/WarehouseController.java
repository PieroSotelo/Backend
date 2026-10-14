package pe.edu.vallegrande.losQueensAgro.rest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.edu.vallegrande.losQueensAgro.model.Warehouse;
import pe.edu.vallegrande.losQueensAgro.service.WarehouseService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/warehouses")
@RequiredArgsConstructor
public class WarehouseController {

    private final WarehouseService warehouseService;

    @GetMapping
    public Flux<Warehouse> findAll() {
        return warehouseService.findAll();
    }

    @GetMapping("/state/{state}")
    public Flux<Warehouse> findByState(@PathVariable String state) {
        return warehouseService.findByState(state);
    }

    @GetMapping("/{id}")
    public Mono<Warehouse> findById(@PathVariable String id) {
        return warehouseService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Warehouse> create(@Valid @RequestBody Warehouse warehouse) {
        return warehouseService.create(warehouse);
    }

    @PutMapping("/{id}")
    public Mono<Warehouse> update(@PathVariable String id, @Valid @RequestBody Warehouse warehouse) {
        return warehouseService.update(id, warehouse);
    }

    @PatchMapping("/{id}/delete")
    public Mono<Warehouse> delete(@PathVariable String id) {
        return warehouseService.delete(id);
    }

    @PatchMapping("/{id}/restore")
    public Mono<Warehouse> restore(@PathVariable String id) {
        return warehouseService.restore(id);
    }
}
