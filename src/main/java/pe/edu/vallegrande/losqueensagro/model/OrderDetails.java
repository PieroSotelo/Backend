package pe.edu.vallegrande.losqueensagro.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Table("order_details")
public class OrderDetails {

    @Id
    private Integer id;

    @Column("sale_order_id")
    private Integer saleOrderId;

    @Column("product_id")
    private String productId;

    private BigDecimal quantity;

    @Column("sub_total")
    private BigDecimal subTotal;

    @Transient
    private BigDecimal unitPrice;
}