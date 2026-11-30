package pe.edu.vallegrande.losqueensagro.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losqueensagro.model.Stock;
import pe.edu.vallegrande.losqueensagro.repository.mongo.ProductRepository;
import pe.edu.vallegrande.losqueensagro.repository.sql.StockRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class StockService {

    private static final String ACTIVE = "A";
    private static final String PRODUCT_ID_REQUIRED = "El ID del producto es obligatorio";
    private static final String PRODUCT_NOT_FOUND = "El producto indicado no existe";

    private final StockRepository repository;
    private final ProductRepository productRepository;

    public Flux<Stock> findAll() {
        return repository.findAll();
    }

    public Mono<Stock> findById(Integer id) {
        return repository.findById(id);
    }

    public Mono<Stock> create(Stock stock) {
        normalizeCreatedStock(stock);
        return validateProductExists(stock.getProductId())
                .then(Mono.defer(() -> repository.save(stock)));
    }

    public Mono<Stock> update(Integer id, Stock stock) {
        String productId = normalizedProductId(stock);
        return repository.findById(id)
                .flatMap(existing -> validateProductExists(productId)
                        .then(Mono.defer(() ->
                                persistUpdatedStock(existing, stock, productId))));
    }

    private void normalizeCreatedStock(Stock stock) {
        stock.setProductId(normalizedProductId(stock));
        if (stock.getLastUpdate() == null) {
            stock.setLastUpdate(LocalDateTime.now());
        }
        if (stock.getStatus() == null || stock.getStatus().isBlank()) {
            stock.setStatus(ACTIVE);
        }
    }

    private String normalizedProductId(Stock stock) {
        return stock.getProductId() == null
                ? null
                : stock.getProductId().trim();
    }

    private Mono<Stock> persistUpdatedStock(
            Stock existing,
            Stock stock,
            String productId) {
        existing.setProductId(productId);
        existing.setWarehouseId(stock.getWarehouseId());
        existing.setQuantity(stock.getQuantity());
        existing.setLastUpdate(normalizedUpdateDate(stock));
        existing.setStatus(normalizedStatus(stock, existing));
        return repository.save(existing);
    }

    private LocalDateTime normalizedUpdateDate(Stock stock) {
        return stock.getLastUpdate() != null
                ? stock.getLastUpdate()
                : LocalDateTime.now();
    }

    private String normalizedStatus(Stock stock, Stock existing) {
        return stock.getStatus() != null && !stock.getStatus().isBlank()
                ? stock.getStatus()
                : existing.getStatus();
    }

    private Mono<Void> validateProductExists(String productId) {
        if (productId == null || productId.isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, PRODUCT_ID_REQUIRED));
        }
        return productRepository.existsById(productId)
                .flatMap(exists -> Boolean.TRUE.equals(exists)
                        ? Mono.empty()
                        : Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                PRODUCT_NOT_FOUND)));
    }
}