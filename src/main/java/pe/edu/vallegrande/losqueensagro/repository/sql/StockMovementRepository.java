package pe.edu.vallegrande.losqueensagro.repository.sql;

import org.springframework.data.r2dbc.repository.R2dbcRepository;
import pe.edu.vallegrande.losqueensagro.model.StockMovement;

public interface StockMovementRepository extends R2dbcRepository<StockMovement, Integer> {
}
