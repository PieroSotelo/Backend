package pe.edu.vallegrande.losQueensAgro.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pe.edu.vallegrande.losQueensAgro.model.Product;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.ProductRepository;
import pe.edu.vallegrande.losQueensAgro.service.ProductService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;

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
        product.setState(ACTIVE);
        product.setCreatedDate(LocalDateTime.now());
        return productRepository.save(product);
    }

    @Override
    public Mono<Product> update(String id, Product product) {
        return productRepository.findById(id)
                .flatMap(existing -> {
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
                });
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
}
