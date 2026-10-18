package pe.edu.vallegrande.losQueensAgro.rest;

//Importamos las herramientas que utilizaremos
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.web.bind.annotation.*;
import pe.edu.vallegrande.losQueensAgro.model.Product;
import pe.edu.vallegrande.losQueensAgro.service.ProductService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    //GET /api/products - Listar todos
    @GetMapping
    public Flux<Product> listAll() {
        return productService.findAll();
    }    

    //GET /api/products/state/{state} - Listar por estado
    @GetMapping("/state/{state}")
    public Flux<Product> listByState(@PathVariable String state) {
        return productService.findByState(state);
    }

    //GET /api/products/{id} - Listar por ID
    @GetMapping("/{id}")
    public Mono<Product> getById(@PathVariable String id) {
        return productService.findById(id);
    }

    //POST /api/products - Crear un nuevo producto
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Product> create(@Valid @RequestBody Product product) {
        return productService.create(product);
    }

    //PUT /api/products/{id} - Actualizar un producto existente
    @PutMapping("/{id}")
    public Mono<Product> update(@PathVariable String id, @Valid @RequestBody Product product) {
        return productService.update(id, product);
    }
    
    //PATCH /api/products/{id}/delete - Eliminar un producto por su ID
    @PatchMapping("/{id}/delete")
    public Mono<Product> delete(@PathVariable String id) {
        return productService.delete(id);
    }

    //PATCH /api/products/{id}/restore - Restaurar un producto eliminado por su ID
    @PatchMapping("/{id}/restore")
    public Mono<Product> restore(@PathVariable String id) {
        return productService.restore(id);
    }

    //POST /api/products/import - Importar un archivo CSV hacia MongoDB
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<ResponseEntity<String>> importFromCsv(@RequestPart("file") FilePart file) {
        return productService.importFromCsv(file)
                .map(count -> ResponseEntity.ok("Se importaron " + count + " productos en MongoDB"));
    }

    //GET /api/products/export?state=T|A|I - Descargar productos como CSV
    @GetMapping(value = "/export", produces = "text/csv")
    public Mono<ResponseEntity<String>> exportToCsv(
            @RequestParam(defaultValue = "T") String state) {
        return productService.exportToCsv(state)
                .map(csv -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=products.csv")
                        .contentType(MediaType.parseMediaType("text/csv"))
                        .body(csv));
    }

    //GET /api/products/export/excel?state=T|A|I - Descargar productos como Excel
    @GetMapping("/export/excel")
    public Mono<ResponseEntity<byte[]>> exportToExcel(
            @RequestParam(defaultValue = "T") String state) {
        return productService.exportToExcel(state)
                .map(bytes -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=products.xlsx")
                        .contentType(MediaType.parseMediaType(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                        .body(bytes));
    }

    //GET /api/products/export/pdf?state=T|A|I - Descargar productos como PDF
    @GetMapping("/export/pdf")
    public Mono<ResponseEntity<byte[]>> exportToPdf(
            @RequestParam(defaultValue = "T") String state) {
        return productService.exportToPdf(state)
                .map(bytes -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=products.pdf")
                        .contentType(MediaType.APPLICATION_PDF)
                        .body(bytes));
    }
}
