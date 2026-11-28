package pe.edu.vallegrande.losqueensagro.rest;

import lombok.AllArgsConstructor;
import lombok.Data;
import pe.edu.vallegrande.losqueensagro.model.OrderDetails;
import pe.edu.vallegrande.losqueensagro.model.SaleOrder;

import java.util.List;

@Data
@AllArgsConstructor
public class SaleOrderTransactionResponse {

    private SaleOrder saleOrder;
    private List<OrderDetails> items;
}