package pe.edu.vallegrande.losqueensagro.service;

import pe.edu.vallegrande.losqueensagro.model.SaleOrder;
import pe.edu.vallegrande.losqueensagro.rest.SaleOrderTransactionRequest;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SaleOrderService {

    Flux<SaleOrder> findAll();

    Mono<SaleOrder> findById(Integer id);

    Mono<SaleOrder> findTransactionById(Integer id);

    Mono<SaleOrder> create(SaleOrder saleOrder);

    Mono<SaleOrder> createTransaction(SaleOrderTransactionRequest request);

    Mono<SaleOrder> update(Integer id, SaleOrder saleOrder);
}