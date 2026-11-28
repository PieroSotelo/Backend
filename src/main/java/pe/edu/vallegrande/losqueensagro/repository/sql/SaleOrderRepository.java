package pe.edu.vallegrande.losqueensagro.repository.sql;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import pe.edu.vallegrande.losqueensagro.model.SaleOrder;

public interface SaleOrderRepository extends ReactiveCrudRepository<SaleOrder, Integer> {
}