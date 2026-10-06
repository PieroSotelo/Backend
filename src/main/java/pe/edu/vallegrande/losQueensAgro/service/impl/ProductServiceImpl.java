package pe.edu.vallegrande.losQueensAgro.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losQueensAgro.model.Product;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.CategoryRepository;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.ProductRepository;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.SupplierRepository;
import pe.edu.vallegrande.losQueensAgro.service.ProductService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;

    private static final String ACTIVE = "A";
    private static final String INACTIVE = "I";

    @Override
    public Flux<Product> findAll() {
        return productRepository.findAll();
    }

    @Override
    public Flux<Product> findByState(String state) {
        return productRepository.findByState(state);
    }

    @Override
    public Mono<Product> findById(String id) {
        return productRepository.findById(id);
    }

    @Override
    public Mono<Product> create(Product product) {
        return validateReferences(product)
                .then(Mono.defer(() -> {
                    product.setState(ACTIVE);
                    product.setCreatedDate(LocalDateTime.now());
                    return productRepository.save(product);
                }));
    }

    @Override
    public Mono<Product> update(String id, Product product) {
        return productRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Producto no encontrado")))
                .flatMap(existing -> validateReferences(product)
                        .then(Mono.defer(() -> {
                            existing.setCategoryId(product.getCategoryId());
                            existing.setSupplierId(product.getSupplierId());
                            existing.setName(product.getName());
                            existing.setDescription(product.getDescription());
                            existing.setMediaUnit(product.getMediaUnit());
                            existing.setUnitPrice(product.getUnitPrice());
                            existing.setQuantity(product.getQuantity());
                            existing.setExpirationDate(product.getExpirationDate());
                            existing.setUpdateDate(LocalDateTime.now());
                            return productRepository.save(existing);
                        })));
    }

    @Override
    public Mono<Product> delete(String id) {
        return productRepository.findById(id)
                .flatMap(existing -> {
                    existing.setState(INACTIVE);
                    existing.setDeletedDate(LocalDateTime.now());
                    return productRepository.save(existing);
                });
    }

    @Override
    public Mono<Product> restore(String id) {
        return productRepository.findById(id)
                .flatMap(existing -> {
                    existing.setState(ACTIVE);
                    existing.setRestoredDate(LocalDateTime.now());
                    return productRepository.save(existing);
                });
    }

    private Mono<Void> validateReferences(Product product) {
        return validateReference(
                product.getCategoryId(),
                () -> categoryRepository.existsById(product.getCategoryId()),
                "La categoría indicada no existe")
                .then(validateReference(
                        product.getSupplierId(),
                        () -> supplierRepository.existsById(product.getSupplierId()),
                        "El proveedor indicado no existe"));
    }

    private Mono<Void> validateReference(String id, Supplier<Mono<Boolean>> existsCheck, String message) {
        if (id == null || id.isBlank()) {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, message));
        }
        return existsCheck.get().flatMap(found -> Boolean.TRUE.equals(found)
                ? Mono.empty()
                : Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, message)));
    }
}
