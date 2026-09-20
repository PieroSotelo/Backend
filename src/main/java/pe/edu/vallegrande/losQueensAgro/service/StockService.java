package pe.edu.vallegrande.losQueensAgro.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pe.edu.vallegrande.losQueensAgro.model.Stock;
import pe.edu.vallegrande.losQueensAgro.repository.sql.StockRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class StockService {

    private static final String ACTIVE = "A";

    private final StockRepository repository;

    public Flux<Stock> findAll() {
        return repository.findAll();
    }

    public Mono<Stock> findById(Integer id) {
        return repository.findById(id);
    }

    public Mono<Stock> create(Stock stock) {
        if (stock.getLastUpdate() == null) {
            stock.setLastUpdate(LocalDateTime.now());
        }
        if (stock.getStatus() == null || stock.getStatus().isBlank()) {
            stock.setStatus(ACTIVE);
        }
        return repository.save(stock);
    }

    public Mono<Stock> update(Integer id, Stock stock) {
        return repository.findById(id)
                .flatMap(existing -> {
                    existing.setProductId(stock.getProductId());
                    existing.setWarehouseId(stock.getWarehouseId());
                    existing.setQuantity(stock.getQuantity());
                    existing.setLastUpdate(stock.getLastUpdate() != null
                            ? stock.getLastUpdate() : LocalDateTime.now());
                        existing.setStatus(stock.getStatus() != null && !stock.getStatus().isBlank()
                            ? stock.getStatus() : existing.getStatus());
                    return repository.save(existing);
                });
    }
}