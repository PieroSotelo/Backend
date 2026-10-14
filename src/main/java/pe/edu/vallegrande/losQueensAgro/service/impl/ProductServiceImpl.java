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
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;

    private static final String ACTIVE = "A";
    private static final String INACTIVE = "I";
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

    @Override
    public Mono<Integer> importFromCsv(org.springframework.http.codec.multipart.FilePart file) {
        if (file == null || file.filename().isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Debe seleccionar un archivo CSV"));
        }
        return file.content()
                .reduce(new StringBuilder(), (content, buffer) -> {
                    byte[] bytes = new byte[buffer.readableByteCount()];
                    buffer.read(bytes);
                    org.springframework.core.io.buffer.DataBufferUtils.release(buffer);
                    content.append(new String(bytes, java.nio.charset.StandardCharsets.UTF_8));
                    return content;
                })
                .map(StringBuilder::toString)
                .flatMapMany(this::parseProducts)
                .concatMap(this::create)
                .count()
                .map(Math::toIntExact);
    }

    @Override
    public Mono<String> exportToCsv() {
        return productRepository.findAll()
                .map(this::toCsvRow)
                .collectList()
                .map(rows -> {
                    List<String> lines = new ArrayList<>(rows.size() + 1);
                    lines.add(CSV_HEADER);
                    lines.addAll(rows);
                    return String.join("\n", lines) + "\n";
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

    private Flux<Product> parseProducts(String content) {
        List<String> lines = content.lines()
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();

        if (lines.isEmpty()) {
            return Flux.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El archivo CSV está vacío"));
        }

        String header = lines.getFirst();
        if (!CSV_HEADER.equalsIgnoreCase(header)) {
            return Flux.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El encabezado debe ser: " + CSV_HEADER));
        }

        return Flux.fromIterable(lines.subList(1, lines.size()))
                .index()
                .map(entry -> parseProduct(entry.getT1().intValue() + 2, entry.getT2()));
    }

    private Product parseProduct(int lineNumber, String line) {
        List<String> values = parseCsvLine(line);
        if (values.size() != 9) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La línea " + lineNumber + " debe contener 9 columnas");
        }

        try {
            return Product.builder()
                    .categoryId(required(values.get(0), "category_id", lineNumber))
                    .supplierId(required(values.get(1), "supplier_id", lineNumber))
                    .name(required(values.get(2), "name", lineNumber))
                    .description(values.get(3))
                    .mediaUnit(values.get(4))
                    .unitPrice(parseDouble(values.get(5), "unit_price", lineNumber))
                    .quantity(parseInteger(values.get(6), "quantity", lineNumber))
                    .expirationDate(parseDate(values.get(7), "expiration_date", lineNumber))
                    .state(values.get(8).isBlank() ? ACTIVE : values.get(8))
                    .build();
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Datos inválidos en la línea " + lineNumber, exception);
        }
    }

    private List<String> parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;

        for (int index = 0; index < line.length(); index++) {
            char current = line.charAt(index);
            if (current == '"') {
                if (quoted && index + 1 < line.length() && line.charAt(index + 1) == '"') {
                    value.append('"');
                    index++;
                } else {
                    quoted = !quoted;
                }
            } else if (current == ',' && !quoted) {
                values.add(value.toString().trim());
                value.setLength(0);
            } else {
                value.append(current);
            }
        }
        if (quoted) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV con comillas sin cerrar");
        }
        values.add(value.toString().trim());
        return values;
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
                csvValue(product.getCategoryId()),
                csvValue(product.getSupplierId()),
                csvValue(product.getName()),
                csvValue(product.getDescription()),
                csvValue(product.getMediaUnit()),
                csvValue(product.getUnitPrice()),
                csvValue(product.getQuantity()),
                csvValue(product.getExpirationDate()),
                csvValue(product.getState()));
    }

    private String csvValue(Object value) {
        if (value == null) {
            return "";
        }
        String text = value.toString();
        if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}
