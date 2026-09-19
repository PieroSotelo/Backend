package pe.edu.vallegrande.losQueensAgro.repository.sql;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import pe.edu.vallegrande.losQueensAgro.model.OrderDetails;
import reactor.core.publisher.Flux;

public interface OrderDetailsRepository extends R2dbcRepository<OrderDetails, Integer> {
	Flux<OrderDetails> findBySaleOrderId(Integer saleOrderId);
}