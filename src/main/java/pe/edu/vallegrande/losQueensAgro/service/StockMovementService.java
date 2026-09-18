package pe.edu.vallegrande.losQueensAgro.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import pe.edu.vallegrande.losQueensAgro.model.StockMovement;
import pe.edu.vallegrande.losQueensAgro.repository.sql.StockMovementRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
public class StockMovementService {

    @Autowired
    private StockMovementRepository repository;

    public Flux<StockMovement> findAll() {
        return repository.findAll();
    }

    public Mono<StockMovement> findById(Integer id) {
        return repository.findById(id);
    }

    public Mono<StockMovement> save(StockMovement stockMovement) {
        if (stockMovement.getMovementDate() == null) {
            stockMovement.setMovementDate(LocalDateTime.now());
        }
        return repository.save(stockMovement);
    }

    public Mono<StockMovement> update(Integer id, StockMovement stockMovement) {
        return repository.findById(id)
                .flatMap(existingStockMovement -> {
                    existingStockMovement.setOrderDetailsId(stockMovement.getOrderDetailsId());
                    existingStockMovement.setMovementType(stockMovement.getMovementType());
                    existingStockMovement.setQuantity(stockMovement.getQuantity());
                    existingStockMovement.setReason(stockMovement.getReason());
                    existingStockMovement.setMovementDate(stockMovement.getMovementDate() != null ? stockMovement.getMovementDate() : existingStockMovement.getMovementDate());
                    existingStockMovement.setPersonId(stockMovement.getPersonId());
                    existingStockMovement.setProductId(stockMovement.getProductId());
                    existingStockMovement.setWarehouseId(stockMovement.getWarehouseId());
                    return repository.save(existingStockMovement);
                });
    }
}
