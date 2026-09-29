package pe.edu.vallegrande.losQueensAgro.rest;

import jakarta.validation.Valid;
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
import pe.edu.vallegrande.losQueensAgro.model.SaleOrder;
import pe.edu.vallegrande.losQueensAgro.service.SaleOrderService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/sale-orders")
@RequiredArgsConstructor
public class SaleOrderController {

    private final SaleOrderService saleOrderService;

    @GetMapping
    public Flux<SaleOrder> listAll() {
        return saleOrderService.findAll();
    }

    @GetMapping("/{id}")
    public Mono<ResponseEntity<SaleOrder>> getById(@PathVariable Integer id) {
        return saleOrderService.findTransactionById(id)
                .map(ResponseEntity::ok)
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<SaleOrder> create(@Valid @RequestBody SaleOrderTransactionRequest request) {
        return saleOrderService.createTransaction(request);
    }

    @PutMapping("/{id}")
    public Mono<ResponseEntity<SaleOrder>> update(@PathVariable Integer id,
                                                   @Valid @RequestBody SaleOrder saleOrder) {
        return saleOrderService.update(id, saleOrder)
                .map(ResponseEntity::ok)
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}