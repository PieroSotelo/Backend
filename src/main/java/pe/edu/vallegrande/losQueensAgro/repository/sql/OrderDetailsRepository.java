package pe.edu.vallegrande.losQueensAgro.repository.sql;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import pe.edu.vallegrande.losQueensAgro.model.OrderDetails;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface OrderDetailsRepository extends ReactiveCrudRepository<OrderDetails, Integer> {
    Flux<OrderDetails> findBySaleOrderId(Integer saleOrderId);
    Mono<Void> deleteBySaleOrderId(Integer saleOrderId);
}