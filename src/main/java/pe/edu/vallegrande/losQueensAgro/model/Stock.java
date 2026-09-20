package pe.edu.vallegrande.losQueensAgro.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("stock")
public class Stock {

    @Id
    private Integer id;

    @Column("product_id")
    private String productId;

    @Column("warehouse_id")
    private String warehouseId;

    private Integer quantity;

    @Column("last_update")
    private LocalDateTime lastUpdate;

    private String status;
}