package pe.edu.vallegrande.losQueensAgro.repository.sql;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import pe.edu.vallegrande.losQueensAgro.model.SaleOrder;

public interface SaleOrderRepository extends R2dbcRepository<SaleOrder, Integer> {
}