package pe.edu.vallegrande.losQueensAgro.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("sale_order")
public class SaleOrder {

    @Id
    private Integer id;

    @Column("person_id")
    private String personId;

    @Column("warehouse_id")
    private String warehouseId;

    @Column("sale_order_date")
    private LocalDateTime saleOrderDate;

    private String status;

    private BigDecimal total;

    @Column("delivery_type")
    private String deliveryType;

    @Column("payment_method")
    private String paymentMethod;

    private String notes;

    @Transient
    private List<OrderDetails> items;
}