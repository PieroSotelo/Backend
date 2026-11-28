package pe.edu.vallegrande.losqueensagro.model;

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
@Table("stock_movement")
public class StockMovement {

    @Id
    private Integer id;

    @Column("order_Details_id")
    private Integer orderDetailsId;

    @Column("movement_type")
    private String movementType;

    private Integer quantity;

    private String reason;

    @Column("movement_date")
    private LocalDateTime movementDate;

    @Column("person_id")
    private String personId;

    @Column("product_id")
    private String productId;

    @Column("warehouse_id")
    private String warehouseId;

}
