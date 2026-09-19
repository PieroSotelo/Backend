package pe.edu.vallegrande.losQueensAgro.rest;

import lombok.AllArgsConstructor;
import lombok.Data;
import pe.edu.vallegrande.losQueensAgro.model.OrderDetails;
import pe.edu.vallegrande.losQueensAgro.model.SaleOrder;

import java.util.List;

@Data
@AllArgsConstructor
public class SaleOrderTransactionResponse {

    private SaleOrder saleOrder;
    private List<OrderDetails> items;
}