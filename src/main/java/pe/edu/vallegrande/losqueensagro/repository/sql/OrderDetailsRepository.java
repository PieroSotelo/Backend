package pe.edu.vallegrande.losqueensagro.repository.sql;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import pe.edu.vallegrande.losqueensagro.model.OrderDetails;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface OrderDetailsRepository extends ReactiveCrudRepository<OrderDetails, Integer> {
    Flux<OrderDetails> findBySaleOrderId(Integer saleOrderId);
    Mono<Void> deleteBySaleOrderId(Integer saleOrderId);
}