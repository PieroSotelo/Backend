package pe.edu.vallegrande.losqueensagro.service.impl;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losqueensagro.model.Product;
import pe.edu.vallegrande.losqueensagro.repository.mongo.CategoryRepository;
import pe.edu.vallegrande.losqueensagro.repository.mongo.ProductRepository;
import pe.edu.vallegrande.losqueensagro.repository.mongo.SupplierRepository;
import pe.edu.vallegrande.losqueensagro.service.ProductService;
import pe.edu.vallegrande.losqueensagro.service.support.CsvContentReader;
import pe.edu.vallegrande.losqueensagro.service.support.CsvLineParser;
import pe.edu.vallegrande.losqueensagro.service.support.CsvValueFormatter;
import pe.edu.vallegrande.losqueensagro.service.support.LifecycleTransitionSupport;
import pe.edu.vallegrande.losqueensagro.service.support.ProductReportExporter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

@Service
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final ProductReportExporter productReportExporter;

    public ProductServiceImpl(ProductRepository productRepository,
                              CategoryRepository categoryRepository,
                              SupplierRepository supplierRepository,
                              ProductReportExporter productReportExporter) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
        this.productReportExporter = productReportExporter;
    }

    private static final String ACTIVE = "A";
    private static final String INACTIVE = "I";
    private static final String ALL_STATES = "T";
    private static final int MIN_IMPORT_RECORDS = 10;
    private static final int CSV_LINE_NUMBER_OFFSET = 2;
    private static final int PRODUCT_COLUMN_COUNT = 9;
    private static final int CATEGORY_COLUMN = 0;
    private static final int SUPPLIER_COLUMN = 1;
    private static final int NAME_COLUMN = 2;
    private static final int DESCRIPTION_COLUMN = 3;
    private static final int MEDIA_UNIT_COLUMN = 4;
    private static final int UNIT_PRICE_COLUMN = 5;
    private static final int QUANTITY_COLUMN = 6;
    private static final int EXPIRATION_DATE_COLUMN = 7;
    private static final int STATE_COLUMN = 8;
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
                .flatMapMany(this::parseProducts)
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
                .map(rows -> {
                    List<String> lines = new ArrayList<>(rows.size() + 1);
                    lines.add(CSV_HEADER);
                    lines.addAll(rows);
                    return String.join("\n", lines) + "\n";
                });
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

    private Flux<Product> parseProducts(String content) {
        List<String> lines = normalizedLines(content);
        validateImportHeader(lines);
        List<String> productLines = importRecords(lines);
        return toProducts(productLines);
    }

    private List<String> normalizedLines(String content) {
        if (content == null) {
            return List.of();
        }
        return content.lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();
    }

    private void validateImportHeader(List<String> lines) {
        if (lines.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El archivo CSV está vacío");
        }
        String header = lines.getFirst();
        if (!CSV_HEADER.equalsIgnoreCase(header)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El encabezado debe ser: " + CSV_HEADER);
        }
    }

    private List<String> importRecords(List<String> lines) {
        List<String> productLines = lines.subList(1, lines.size());
        if (productLines.size() < MIN_IMPORT_RECORDS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El archivo CSV debe contener al menos " + MIN_IMPORT_RECORDS + " productos");
        }
        return productLines;
    }

    private Flux<Product> toProducts(List<String> productLines) {
        return Flux.fromIterable(productLines)
                .index()
                .map(entry -> parseProduct(
                        entry.getT1().intValue() + CSV_LINE_NUMBER_OFFSET,
                        entry.getT2()));
    }

    private Product parseProduct(int lineNumber, String line) {
        return parseProduct(lineNumber, CsvLineParser.parseLine(line));
    }

    private Product parseProduct(int lineNumber, List<String> values) {
        if (values.size() != PRODUCT_COLUMN_COUNT) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La línea " + lineNumber + " debe contener " + PRODUCT_COLUMN_COUNT + " columnas");
        }

        try {
            return Product.builder()
                    .categoryId(required(values.get(CATEGORY_COLUMN), "category_id", lineNumber))
                    .supplierId(required(values.get(SUPPLIER_COLUMN), "supplier_id", lineNumber))
                    .name(required(values.get(NAME_COLUMN), "name", lineNumber))
                    .description(values.get(DESCRIPTION_COLUMN))
                    .mediaUnit(values.get(MEDIA_UNIT_COLUMN))
                    .unitPrice(parseDouble(values.get(UNIT_PRICE_COLUMN), "unit_price", lineNumber))
                    .quantity(parseInteger(values.get(QUANTITY_COLUMN), "quantity", lineNumber))
                    .expirationDate(parseDate(values.get(EXPIRATION_DATE_COLUMN), "expiration_date", lineNumber))
                    .state(values.get(STATE_COLUMN).isBlank() ? ACTIVE : values.get(STATE_COLUMN))
                    .build();
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datos inválidos en la línea " + lineNumber + ": " + exception.getMessage(),
                    exception);
        }
    }

    private String required(String value, String field, int lineNumber) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El campo " + field + " es obligatorio en la línea " + lineNumber);
        }
        return value;
    }

    private Double parseDouble(String value, String field, int lineNumber) {
        try {
            return Double.valueOf(required(value, field, lineNumber));
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El campo " + field + " no es numérico en la línea " + lineNumber);
        }
    }

    private Integer parseInteger(String value, String field, int lineNumber) {
        try {
            return Integer.valueOf(required(value, field, lineNumber));
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El campo " + field + " no es entero en la línea " + lineNumber);
        }
    }

    private LocalDateTime parseDate(String value, String field, int lineNumber) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value);
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El campo " + field + " debe usar formato yyyy-MM-ddTHH:mm:ss en la línea " + lineNumber);
        }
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
