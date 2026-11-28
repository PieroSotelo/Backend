package pe.edu.vallegrande.losqueensagro.rest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.web.bind.annotation.*;
import pe.edu.vallegrande.losqueensagro.model.Product;
import pe.edu.vallegrande.losqueensagro.service.ProductService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductRest {

    private final ProductService productService;

    @GetMapping
    public Flux<Product> listAll() {
        return productService.findAll();
    }    

    @GetMapping("/state/{state}")
    public Flux<Product> listByState(@PathVariable String state) {
        return productService.findByState(state);
    }

    @GetMapping("/{id}")
    public Mono<Product> getById(@PathVariable String id) {
        return productService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Product> create(@Valid @RequestBody Product product) {
        return productService.create(product);
    }

    @PutMapping("/{id}")
    public Mono<Product> update(@PathVariable String id, @Valid @RequestBody Product product) {
        return productService.update(id, product);
    }
    
    @PatchMapping("/{id}/delete")
    public Mono<Product> delete(@PathVariable String id) {
        return productService.delete(id);
    }

    @PatchMapping("/{id}/restore")
    public Mono<Product> restore(@PathVariable String id) {
        return productService.restore(id);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<ResponseEntity<String>> importFromCsv(@RequestPart("file") FilePart file) {
        return productService.importFromCsv(file)
                .map(count -> ResponseEntity.ok("Se importaron " + count + " productos en MongoDB"));
    }

    @GetMapping(value = "/export", produces = "text/csv")
    public Mono<ResponseEntity<String>> exportToCsv(
            @RequestParam(defaultValue = "T") String state) {
        return productService.exportToCsv(state)
                .map(csv -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=products.csv")
                        .contentType(MediaType.parseMediaType("text/csv"))
                        .body(csv));
    }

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
