package pe.edu.vallegrande.losqueensagro.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losqueensagro.model.Product;
import pe.edu.vallegrande.losqueensagro.repository.mongo.CategoryRepository;
import pe.edu.vallegrande.losqueensagro.repository.mongo.ProductRepository;
import pe.edu.vallegrande.losqueensagro.repository.mongo.SupplierRepository;
import pe.edu.vallegrande.losqueensagro.service.ProductService;
import pe.edu.vallegrande.losqueensagro.service.support.CsvContentReader;
import pe.edu.vallegrande.losqueensagro.service.support.CsvValueFormatter;
import pe.edu.vallegrande.losqueensagro.service.support.LifecycleTransitionSupport;
import pe.edu.vallegrande.losqueensagro.service.support.ProductCsvParser;
import pe.edu.vallegrande.losqueensagro.service.support.ProductReportExporter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final ProductReportExporter productReportExporter;
    private final ProductCsvParser productCsvParser;

    private static final String ACTIVE = "A";
    private static final String INACTIVE = "I";
    private static final String ALL_STATES = "T";
    private static final String CSV_HEADER = "category_id,supplier_id,name,description,media_unit,unit_price,quantity,expiration_date,state";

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
        return LifecycleTransitionSupport.deactivate(
                productRepository.findById(id),
                existing -> existing.setState(INACTIVE),
                existing -> existing.setDeletedDate(LocalDateTime.now()),
                productRepository::save);
    }

    @Override
    public Mono<Product> restore(String id) {
        return LifecycleTransitionSupport.restore(
                productRepository.findById(id),
                existing -> existing.setState(ACTIVE),
                existing -> existing.setRestoredDate(LocalDateTime.now()),
                productRepository::save);
    }

    @Override
    public Mono<Integer> importFromCsv(org.springframework.http.codec.multipart.FilePart file) {
        return CsvContentReader.read(file)
                .flatMapMany(productCsvParser::parse)
                .concatMap(this::create)
                .count()
                .map(Math::toIntExact);
    }

    @Override
    public Mono<String> exportToCsv() {
        return exportToCsv(ALL_STATES);
    }

    @Override
    public Mono<String> exportToCsv(String state) {
        return productsForExport(state)
                .map(this::toCsvRow)
                .collectList()
                .map(rows -> CsvValueFormatter.buildCsv(CSV_HEADER, rows));
    }

    @Override
    public Mono<byte[]> exportToExcel(String state) {
        return productsForExport(state)
                .collectList()
                .flatMap(products -> Mono.fromCallable(() -> productReportExporter.toExcel(products))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    @Override
    public Mono<byte[]> exportToPdf(String state) {
        return productsForExport(state)
                .collectList()
                .flatMap(products -> Mono.fromCallable(() -> productReportExporter.toPdf(products))
                        .subscribeOn(Schedulers.boundedElastic()));
    }

    private Flux<Product> productsForExport(String state) {
        String normalizedState = normalizeExportState(state);
        return ALL_STATES.equals(normalizedState)
                ? productRepository.findAll()
                : productRepository.findByState(normalizedState);
    }

    private String normalizeExportState(String state) {
        String normalized = state == null
                ? ALL_STATES
                : state.trim().toUpperCase(Locale.ROOT);
        if (!ALL_STATES.equals(normalized) && !ACTIVE.equals(normalized) && !INACTIVE.equals(normalized)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El estado debe ser T (todos), A (activos) o I (inactivos)");
        }
        return normalized;
    }

    private Mono<Void> validateReferences(Product product) {
        return validateReference(
                product.getCategoryId(),
                () -> categoryRepository.existsById(product.getCategoryId()),
                "El ID de la categoría es obligatorio",
                "La categoría indicada no existe")
                .then(validateReference(
                        product.getSupplierId(),
                        () -> supplierRepository.existsById(product.getSupplierId()),
                        "El ID del proveedor es obligatorio",
                        "El proveedor indicado no existe"));
    }

    private Mono<Void> validateReference(
            String id,
            Supplier<Mono<Boolean>> existenceLookup,
            String requiredMessage,
            String missingMessage) {
        if (id == null || id.isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, requiredMessage));
        }
        return existenceLookup.get().flatMap(found -> Boolean.TRUE.equals(found)
                ? Mono.empty()
                : Mono.error(new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, missingMessage)));
    }

    private String toCsvRow(Product product) {
        return String.join(",",
                CsvValueFormatter.format(product.getCategoryId()),
                CsvValueFormatter.format(product.getSupplierId()),
                CsvValueFormatter.format(product.getName()),
                CsvValueFormatter.format(product.getDescription()),
                CsvValueFormatter.format(product.getMediaUnit()),
                CsvValueFormatter.format(product.getUnitPrice()),
                CsvValueFormatter.format(product.getQuantity()),
                CsvValueFormatter.format(product.getExpirationDate()),
                CsvValueFormatter.format(product.getState()));
    }
}
