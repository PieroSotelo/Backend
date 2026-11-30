package pe.edu.vallegrande.losqueensagro.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.vallegrande.losqueensagro.model.OrderDetails;
import pe.edu.vallegrande.losqueensagro.model.Product;
import pe.edu.vallegrande.losqueensagro.model.SaleOrder;
import pe.edu.vallegrande.losqueensagro.repository.mongo.PersonRepository;
import pe.edu.vallegrande.losqueensagro.repository.mongo.ProductRepository;
import pe.edu.vallegrande.losqueensagro.repository.sql.SaleOrderRepository;
import pe.edu.vallegrande.losqueensagro.repository.sql.OrderDetailsRepository;
import pe.edu.vallegrande.losqueensagro.rest.SaleOrderTransactionRequest;
import pe.edu.vallegrande.losqueensagro.service.SaleOrderService;
import pe.edu.vallegrande.losqueensagro.service.exception.InvalidResourceException;
import pe.edu.vallegrande.losqueensagro.service.exception.ResourceNotFoundException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Slf4j
@Service
@RequiredArgsConstructor
public class SaleOrderServiceImpl implements SaleOrderService {

    private static final String ACTIVE = "A";
    private static final String KAFKA_TOPIC = "transacciones-eventos";

    private final SaleOrderRepository saleOrderRepository;
    private final OrderDetailsRepository orderDetailsRepository;
    private final PersonRepository personRepository;
    private final ProductRepository productRepository;
    private final ObjectProvider<KafkaTemplate<String, String>> kafkaTemplateProvider;

    @Override
    @Transactional


    public Flux<SaleOrder> findAll() {
        return saleOrderRepository.findAll()
            .flatMap(this::attachDetails);
    }

    @Override
    public Mono<SaleOrder> findById(Integer id) {
        return saleOrderRepository.findById(id);
    }

    @Override
    public Mono<SaleOrder> findTransactionById(Integer id) {
        return saleOrderRepository.findById(id)
                .flatMap(this::attachDetails);
    }

    @Override
    public Mono<SaleOrder> create(SaleOrder saleOrder) {
        if (saleOrder.getSaleOrderDate() == null) {
            saleOrder.setSaleOrderDate(LocalDateTime.now());
        }
        if (saleOrder.getStatus() == null || saleOrder.getStatus().isBlank()) {
            saleOrder.setStatus(ACTIVE);
        }
        return saleOrderRepository.save(saleOrder)
                .doOnSuccess(this::publishSaleOrderEvent);
    }

    @Transactional
    public Mono<SaleOrder> createTransaction(SaleOrderTransactionRequest request) {
        SaleOrder saleOrder = createTransactionOrder(request);
        return validatePerson(request.getPersonId())
                .then(buildTransactionDetails(request))
                .flatMap(details -> saveTransaction(saleOrder, details));
    }

    private SaleOrder createTransactionOrder(SaleOrderTransactionRequest request) {
        SaleOrder saleOrder = new SaleOrder();
        saleOrder.setPersonId(request.getPersonId());
        saleOrder.setWarehouseId(request.getWarehouseId());
        saleOrder.setSaleOrderDate(request.getSaleOrderDate() == null
                ? LocalDateTime.now() : request.getSaleOrderDate());
        saleOrder.setStatus(request.getStatus() == null || request.getStatus().isBlank()
                ? ACTIVE : request.getStatus());
        saleOrder.setDeliveryType(request.getDeliveryType());
        saleOrder.setPaymentMethod(request.getPaymentMethod());
        saleOrder.setNotes(request.getNotes());
        return saleOrder;
    }

    private Mono<java.util.List<OrderDetails>> buildTransactionDetails(
            SaleOrderTransactionRequest request) {
        java.util.List<SaleOrderTransactionRequest.ItemRequest> items = request.getItems() == null
                ? java.util.List.of() : request.getItems();
        return Flux.fromIterable(items)
                .concatMap(this::buildOrderDetails)
                .collectList();
    }

    private Mono<SaleOrder> saveTransaction(SaleOrder saleOrder, java.util.List<OrderDetails> details) {
        saleOrder.setTotal(details.stream()
                .map(OrderDetails::getSubTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        return saleOrderRepository.save(saleOrder)
                .flatMap(savedSaleOrder -> Flux.fromIterable(details)
                        .doOnNext(detail -> detail.setSaleOrderId(savedSaleOrder.getId()))
                        .flatMap(orderDetailsRepository::save)
                        .collectList()
                        .map(items -> {
                            savedSaleOrder.setItems(items);
                            return savedSaleOrder;
                        }))
                .doOnSuccess(this::publishSaleOrderEvent);
    }

    private void publishSaleOrderEvent(SaleOrder saved) {
        if (saved == null) {
            return;
        }
        kafkaTemplateProvider.ifAvailable(kafkaTemplate -> {
            String payload = String.format(
                    "{\"evento\":\"SALE_ORDER_CREATED\",\"orderId\":%s,\"personId\":\"%s\",\"total\":%s}",
                    saved.getId(),
                    saved.getPersonId(),
                    saved.getTotal());
            kafkaTemplate.send(KAFKA_TOPIC, String.valueOf(saved.getId()), payload)
                    .whenComplete((res, ex) -> {
                        if (ex != null) {
                            log.warn("No se pudo publicar evento Kafka para orden {}: {}", saved.getId(), ex.getMessage());
                        } else {
                            log.info("Evento Kafka publicado en {} para orden {}", KAFKA_TOPIC, saved.getId());
                        }
                    });
        });
    }

        private Mono<OrderDetails> buildOrderDetails(SaleOrderTransactionRequest.ItemRequest item) {
        return productRepository.findById(item.getProductId())
            .switchIfEmpty(Mono.error(new ResourceNotFoundException("Producto", item.getProductId())))
                    .flatMap(product -> {
                        validateQuantity(item);
                        BigDecimal requestedQuantity = item.getQuantity();
                        if (product.getQuantity() == null
                                || BigDecimal.valueOf(product.getQuantity()).compareTo(requestedQuantity) < 0) {
                            return Mono.error(new InvalidResourceException(
                                    "Stock insuficiente para el producto: " + item.getProductId()));
                        }

                        product.setQuantity(product.getQuantity() - requestedQuantity.intValueExact());
                        product.setUpdateDate(LocalDateTime.now());
                        return productRepository.save(product)
                                .map(savedProduct -> createDetails(item, savedProduct));
                    });
        }

        private Mono<Void> validatePerson(String personId) {
            if (personId == null) {
                return Mono.error(new InvalidResourceException("El ID de la persona es obligatorio"));
            }
            return personRepository.findById(personId)
                    .switchIfEmpty(Mono.error(new ResourceNotFoundException("Persona", personId)))
                    .then();
        }
        private void validateQuantity(SaleOrderTransactionRequest.ItemRequest item) {
            if (item.getQuantity() == null || item.getQuantity().signum() <= 0
                    || item.getQuantity().stripTrailingZeros().scale() > 0) {
                throw new InvalidResourceException("La cantidad debe ser un entero mayor que cero");
            }
        }

        private Mono<SaleOrder> attachDetails(SaleOrder saleOrder) {
            return orderDetailsRepository.findBySaleOrderId(saleOrder.getId())
                    .concatMap(this::attachUnitPrice)
                    .collectList()
                    .map(items -> {
                        saleOrder.setItems(items);
                        return saleOrder;
                    });
        }

        private Mono<OrderDetails> attachUnitPrice(OrderDetails details) {
            return productRepository.findById(details.getProductId())
                    .map(product -> {
                        if (product.getUnitPrice() != null) {
                            details.setUnitPrice(BigDecimal.valueOf(product.getUnitPrice())
                                    .setScale(2, RoundingMode.HALF_UP));
                        }
                        return details;
                    })
                    .defaultIfEmpty(details);
        }

        private OrderDetails createDetails(SaleOrderTransactionRequest.ItemRequest item, Product product) {
        BigDecimal unitPrice = BigDecimal.valueOf(product.getUnitPrice())
            .setScale(2, RoundingMode.HALF_UP);
        BigDecimal subTotal = unitPrice.multiply(item.getQuantity())
            .setScale(2, RoundingMode.HALF_UP);
        OrderDetails details = new OrderDetails();
        details.setProductId(item.getProductId());
        details.setQuantity(item.getQuantity());
        details.setUnitPrice(unitPrice);
        details.setSubTotal(subTotal);
        return details;
        }

    @Override
    public Mono<SaleOrder> update(Integer id, SaleOrder saleOrder) {
        return saleOrderRepository.findById(id)
                .flatMap(existing -> {
                    existing.setPersonId(saleOrder.getPersonId());
                    existing.setWarehouseId(saleOrder.getWarehouseId());
                    existing.setSaleOrderDate(saleOrder.getSaleOrderDate() != null
                            ? saleOrder.getSaleOrderDate() : existing.getSaleOrderDate());
                    existing.setStatus(saleOrder.getStatus());
                    existing.setTotal(saleOrder.getTotal());
                    existing.setDeliveryType(saleOrder.getDeliveryType());
                    existing.setPaymentMethod(saleOrder.getPaymentMethod());
                    existing.setNotes(saleOrder.getNotes());
                    return saleOrderRepository.save(existing);
                });
    }
}