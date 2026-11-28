package pe.edu.vallegrande.losqueensagro.repository.sql;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import pe.edu.vallegrande.losqueensagro.model.Stock;

public interface StockRepository extends R2dbcRepository<Stock, Integer> {
}