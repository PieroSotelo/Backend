package pe.edu.vallegrande.losqueensagro.service;

import pe.edu.vallegrande.losqueensagro.model.OrderDetails;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface OrderDetailsService {
    Flux<OrderDetails> findAll();
    Mono<OrderDetails> findById(Integer id);
    Mono<OrderDetails> save(OrderDetails details);
    Mono<OrderDetails> update(Integer id, OrderDetails details);
}
