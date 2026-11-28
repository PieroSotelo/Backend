package pe.edu.vallegrande.losqueensagro.rest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class SaleOrderTransactionRequest {

    @NotBlank(message = "El personId es obligatorio")
    @Pattern(regexp = "^[0-9a-fA-F]{24}$", message = "El personId debe ser un ID válido de 24 caracteres")
    private String personId;

    @NotBlank(message = "El warehouseId es obligatorio")
    @Pattern(regexp = "^[0-9a-fA-F]{24}$", message = "El warehouseId debe ser un ID válido de 24 caracteres")
    private String warehouseId;

    private LocalDateTime saleOrderDate;
    private String status;
    private String deliveryType;
    private String paymentMethod;
    private String notes;

    @NotEmpty(message = "Debe enviar al menos un ítem")
    @Valid
    private List<ItemRequest> items;

    @Data
    public static class ItemRequest {

        @NotBlank(message = "El productId es obligatorio")
        @Pattern(regexp = "^[0-9a-fA-F]{24}$", message = "El productId debe ser un ID válido de 24 caracteres")
        private String productId;

        @NotNull(message = "La cantidad es obligatoria")
        private BigDecimal quantity;
    }
}