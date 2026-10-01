package pe.edu.vallegrande.losQueensAgro.service;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losQueensAgro.model.Stock;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.ProductRepository;
import pe.edu.vallegrande.losQueensAgro.repository.sql.StockRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class StockService {

    private static final String ACTIVE = "A";

    private final StockRepository repository;
    private final ProductRepository productRepository;

    public Flux<Stock> findAll() {
        return repository.findAll();
    }

    public Mono<Stock> findById(Integer id) {
        return repository.findById(id);
    }

    public Mono<Stock> create(Stock stock) {
        if (stock.getProductId() != null) {
            stock.setProductId(stock.getProductId().trim());
        }
        if (stock.getLastUpdate() == null) {
            stock.setLastUpdate(LocalDateTime.now());
        }
        if (stock.getStatus() == null || stock.getStatus().isBlank()) {
            stock.setStatus(ACTIVE);
        }
        return validateProductExists(stock.getProductId())
                .then(Mono.defer(() -> repository.save(stock)));
    }

    public Mono<Stock> update(Integer id, Stock stock) {
        String productId = stock.getProductId() == null ? null : stock.getProductId().trim();
        return repository.findById(id)
            .flatMap(existing -> validateProductExists(productId)
                        .then(Mono.defer(() -> {
                    existing.setProductId(productId);
                            existing.setWarehouseId(stock.getWarehouseId());
                            existing.setQuantity(stock.getQuantity());
                            existing.setLastUpdate(stock.getLastUpdate() != null
                                    ? stock.getLastUpdate() : LocalDateTime.now());
                            existing.setStatus(stock.getStatus() != null && !stock.getStatus().isBlank()
                                    ? stock.getStatus() : existing.getStatus());
                            return repository.save(existing);
                        })));
    }

    private Mono<Void> validateProductExists(String productId) {
        if (productId == null || productId.isBlank()) {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "productId es obligatorio"));
        }
        return productRepository.existsById(productId)
                .flatMap(exists -> exists
                        ? Mono.empty()
                        : Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                "Producto no encontrado: " + productId)));
    }
}