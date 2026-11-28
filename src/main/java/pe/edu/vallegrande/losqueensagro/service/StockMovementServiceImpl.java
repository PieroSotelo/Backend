package pe.edu.vallegrande.losqueensagro.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pe.edu.vallegrande.losqueensagro.model.StockMovement;
import pe.edu.vallegrande.losqueensagro.repository.mongo.PersonRepository;
import pe.edu.vallegrande.losqueensagro.repository.mongo.ProductRepository;
import pe.edu.vallegrande.losqueensagro.repository.sql.StockMovementRepository;
import pe.edu.vallegrande.losqueensagro.service.exception.ResourceNotFoundException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class StockMovementServiceImpl implements StockMovementService {

    private final StockMovementRepository repository;
    private final PersonRepository personRepository;
    private final ProductRepository productRepository;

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
        return Mono.zip(
                        personRepository.existsById(stockMovement.getPersonId()),
                        productRepository.existsById(stockMovement.getProductId()))
                .flatMap(exists -> {
                    if (!exists.getT1()) {
                        return Mono.error(new ResourceNotFoundException("Persona", stockMovement.getPersonId()));
                    }
                    if (!exists.getT2()) {
                        return Mono.error(new ResourceNotFoundException("Producto", stockMovement.getProductId()));
                    }
                    return repository.save(stockMovement);
                });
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
