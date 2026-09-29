package pe.edu.vallegrande.losQueensAgro.repository.sql;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import pe.edu.vallegrande.losQueensAgro.model.SaleOrder;

public interface SaleOrderRepository extends ReactiveCrudRepository<SaleOrder, Integer> {
}