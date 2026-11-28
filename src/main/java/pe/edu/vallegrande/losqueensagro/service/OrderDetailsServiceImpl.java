package pe.edu.vallegrande.losqueensagro.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pe.edu.vallegrande.losqueensagro.model.OrderDetails;
import pe.edu.vallegrande.losqueensagro.repository.sql.OrderDetailsRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class OrderDetailsServiceImpl implements OrderDetailsService {

    private final OrderDetailsRepository repository;

    public Flux<OrderDetails> findAll() {
        return repository.findAll();
    }

    public Mono<OrderDetails> findById(Integer id) {
        return repository.findById(id);
    }

    public Mono<OrderDetails> save(OrderDetails details) {
        return repository.save(details);
    }

    public Mono<OrderDetails> update(Integer id, OrderDetails details) {
        return repository.findById(id)
                .flatMap(existing -> {
                    existing.setSaleOrderId(details.getSaleOrderId());
                    existing.setProductId(details.getProductId());
                    existing.setQuantity(details.getQuantity());
                    existing.setSubTotal(details.getSubTotal());
                    return repository.save(existing);
                });
    }
}