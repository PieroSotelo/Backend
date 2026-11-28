package pe.edu.vallegrande.losqueensagro.rest;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.edu.vallegrande.losqueensagro.model.StockMovement;
import pe.edu.vallegrande.losqueensagro.service.StockMovementServiceImpl;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/v1/stock-movements")
@RequiredArgsConstructor
public class StockMovementRest {

    private final StockMovementServiceImpl service;

    @GetMapping
    public Flux<StockMovement> getAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public Mono<ResponseEntity<StockMovement>> getById(@PathVariable Integer id) {
        return service.findById(id)
                .map(stockMovement -> ResponseEntity.ok(stockMovement))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<StockMovement> create(@RequestBody StockMovement stockMovement) {
        return service.save(stockMovement);
    }

    @PutMapping("/{id}")
    public Mono<ResponseEntity<StockMovement>> update(@PathVariable Integer id, @RequestBody StockMovement stockMovement) {
        return service.update(id, stockMovement)
                .map(updatedStockMovement -> ResponseEntity.ok(updatedStockMovement))
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
