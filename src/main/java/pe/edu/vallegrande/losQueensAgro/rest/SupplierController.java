package pe.edu.vallegrande.losQueensAgro.rest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.web.bind.annotation.*;
import pe.edu.vallegrande.losQueensAgro.model.Supplier;
import pe.edu.vallegrande.losQueensAgro.service.SupplierService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/suppliers")
@RequiredArgsConstructor
public class SupplierController {

    private final SupplierService supplierService;

    // GET /api/suppliers - Listar todos
    @GetMapping
    public Flux<Supplier> listAll() {
        return supplierService.findAll();
    }

    // GET /api/suppliers/state/{state} - Listar por estado
    @GetMapping("/state/{state}")
    public Flux<Supplier> listByState(@PathVariable String state) {
        return supplierService.findByState(state);
    }

    // GET /api/suppliers/{id} - Obtener por ID
    @GetMapping("/{id}")
    public Mono<Supplier> getById(@PathVariable String id) {
        return supplierService.findById(id);
    }

    // POST /api/suppliers - Crear proveedor
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Supplier> create(@Valid @RequestBody Supplier supplier) {
        return supplierService.create(supplier);
    }

    // PUT /api/suppliers/{id} - Actualizar proveedor
    @PutMapping("/{id}")
    public Mono<Supplier> update(@PathVariable String id,
                                 @Valid @RequestBody Supplier supplier) {
        return supplierService.update(id, supplier);
    }

    // PATCH /api/suppliers/{id}/delete - Eliminar (logico)
    @PatchMapping("/{id}/delete")
    public Mono<Supplier> delete(@PathVariable String id) {
        return supplierService.delete(id);
    }

    // PATCH /api/suppliers/{id}/restore - Restaurar
    @PatchMapping("/{id}/restore")
    public Mono<Supplier> restore(@PathVariable String id) {
        return supplierService.restore(id);
    }

    // POST /api/suppliers/import - Importar CSV hacia MongoDB
    @io.swagger.v3.oas.annotations.Operation(
        summary = "Importar proveedores desde CSV",
        description = "Importa proveedores desde un archivo CSV (máx. 5 MB, si el código lo valida). Encabezado obligatorio: commercial_name,ruc,phone,email,address,ubigeo_code,state"
    )
    @io.swagger.v3.oas.annotations.parameters.RequestBody(
        content = @io.swagger.v3.oas.annotations.media.Content(
            mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
            schema = @io.swagger.v3.oas.annotations.media.Schema(type = "object"),
            schemaProperties = @io.swagger.v3.oas.annotations.media.SchemaProperty(
                name = "file",
                schema = @io.swagger.v3.oas.annotations.media.Schema(type = "string", format = "binary")
            )
        )
    )
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<ResponseEntity<String>> importFromCsv(
            @RequestPart("file") FilePart file) {
        return supplierService.importFromCsv(file)
                .map(count -> ResponseEntity.ok(
                        "Se importaron " + count + " proveedores en MongoDB"));
    }

    // GET /api/suppliers/export?state=T|A|I - Descargar proveedores como CSV
    @GetMapping(value = "/export", produces = "text/csv")
    public Mono<ResponseEntity<String>> exportToCsv(
            @RequestParam(defaultValue = "T") String state) {
        return supplierService.exportToCsv(state)
                .map(csv -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=suppliers.csv")
                        .contentType(MediaType.parseMediaType("text/csv"))
                        .body(csv));
    }

    // GET /api/suppliers/export/excel?state=T|A|I - Descargar proveedores como Excel
    @GetMapping("/export/excel")
    public Mono<ResponseEntity<byte[]>> exportToExcel(
            @RequestParam(defaultValue = "T") String state) {
        return supplierService.exportToExcel(state)
                .map(bytes -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=suppliers.xlsx")
                        .contentType(MediaType.parseMediaType(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                        .body(bytes));
    }

    // GET /api/suppliers/export/pdf?state=T|A|I - Descargar proveedores como PDF
    @GetMapping("/export/pdf")
    public Mono<ResponseEntity<byte[]>> exportToPdf(
            @RequestParam(defaultValue = "T") String state) {
        return supplierService.exportToPdf(state)
                .map(bytes -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=suppliers.pdf")
                        .contentType(MediaType.APPLICATION_PDF)
                        .body(bytes));
    }
}