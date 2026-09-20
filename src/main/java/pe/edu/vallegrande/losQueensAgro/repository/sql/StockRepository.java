package pe.edu.vallegrande.losQueensAgro.repository.sql;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import pe.edu.vallegrande.losQueensAgro.model.Stock;

public interface StockRepository extends R2dbcRepository<Stock, Integer> {
}