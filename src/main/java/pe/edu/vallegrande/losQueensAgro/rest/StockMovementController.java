package pe.edu.vallegrande.losQueensAgro.rest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.edu.vallegrande.losQueensAgro.model.StockMovement;
import pe.edu.vallegrande.losQueensAgro.service.StockMovementService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/v1/stock-movements")
public class StockMovementController {

    @Autowired
    private StockMovementService service;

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
