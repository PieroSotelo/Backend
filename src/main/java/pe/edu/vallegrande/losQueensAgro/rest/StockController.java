package pe.edu.vallegrande.losQueensAgro.rest;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.vallegrande.losQueensAgro.model.Stock;
import pe.edu.vallegrande.losQueensAgro.service.StockService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/stocks")
@RequiredArgsConstructor
public class StockController {

    private final StockService stockService;

    @GetMapping
    public Flux<Stock> findAll() {
        return stockService.findAll();
    }

    @GetMapping("/{id}")
    public Mono<ResponseEntity<Stock>> findById(@PathVariable Integer id) {
        return stockService.findById(id)
                .map(ResponseEntity::ok)
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Stock> create(@RequestBody Stock stock) {
        return stockService.create(stock);
    }

    @PutMapping("/{id}")
    public Mono<ResponseEntity<Stock>> update(@PathVariable Integer id,
                                               @RequestBody Stock stock) {
        return stockService.update(id, stock)
                .map(ResponseEntity::ok)
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}