package pe.edu.vallegrande.losQueensAgro.rest;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class SaleOrderTransactionRequest {

    private String personId;
    private String warehouseId;
    private LocalDateTime saleOrderDate;
    private String status;
    private String deliveryType;
    private String paymentMethod;
    private String notes;
    private List<ItemRequest> items;

    @Data
    public static class ItemRequest {
        private String productId;
        private BigDecimal quantity;
    }
}