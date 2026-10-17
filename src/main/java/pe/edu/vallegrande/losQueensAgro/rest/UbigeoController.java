package pe.edu.vallegrande.losQueensAgro.rest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losQueensAgro.model.Ubigeo;
import pe.edu.vallegrande.losQueensAgro.service.UbigeoService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/api/ubigeo")
@Tag(name = "ubigeo-controller", description = "Endpoints de consulta de ubigeos")
@RequiredArgsConstructor
public class UbigeoController {

    private final UbigeoService ubigeoService;

    @GetMapping
    @Operation(summary = "Get All Ubigeo")
    public Flux<Ubigeo> findAll() {
        return ubigeoService.findAll();
    }

    // GET /api/ubigeo/export - Descargar ubigeos como CSV
    @GetMapping(value = "/export", produces = "text/csv")
    public Mono<ResponseEntity<String>> exportToCsv() {
        return ubigeoService.exportToCsv()
                .map(csv -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=ubigeo.csv")
                        .contentType(MediaType.parseMediaType("text/csv"))
                        .body(csv));
    }

    // GET /api/ubigeo/export/excel - Descargar ubigeos como Excel
    @GetMapping("/export/excel")
    public Mono<ResponseEntity<byte[]>> exportToExcel() {
        return ubigeoService.exportToExcel()
                .map(bytes -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=ubigeos.xlsx")
                        .header(HttpHeaders.CONTENT_TYPE,
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                        .body(bytes));
    }

    // GET /api/ubigeo/export/pdf - Descargar ubigeos como PDF
    @GetMapping("/export/pdf")
    public Mono<ResponseEntity<byte[]>> exportToPdf() {
        return ubigeoService.exportToPdf()
                .map(bytes -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=ubigeos.pdf")
                        .contentType(MediaType.APPLICATION_PDF)
                        .body(bytes));
    }

    // POST /api/ubigeo/import - Importar CSV hacia MongoDB
    @Operation(
        summary = "Importar ubigeos desde CSV",
        description = "Importa ubigeos desde un archivo CSV. Encabezado obligatorio: code,region,province,district"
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
        return ubigeoService.importFromCsv(file)
                .map(ResponseEntity::ok);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get Ubigeo By ID")
    public Mono<Ubigeo> findById(@PathVariable String id) {
        return ubigeoService.findById(id)
                .switchIfEmpty(notFound("Ubigeo no encontrado"));
    }

    @GetMapping("/code/{code}")
    @Operation(summary = "Get Ubigeo By Code")
    public Mono<Ubigeo> findByCode(@PathVariable String code) {
        return ubigeoService.findByCode(code)
                .switchIfEmpty(notFound("Ubigeo no encontrado"));
    }

    @GetMapping("/state/{state}")
    @Operation(summary = "Get Ubigeo By State")
    public Flux<Ubigeo> findByState(@PathVariable String state) {
        return ubigeoService.findByState(state);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create Ubigeo")
    public Mono<Ubigeo> create(@Valid @RequestBody Ubigeo ubigeo) {
        return ubigeoService.create(ubigeo);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update Ubigeo")
    public Mono<Ubigeo> update(@PathVariable String id, @Valid @RequestBody Ubigeo ubigeo) {
        return ubigeoService.update(id, ubigeo);
    }

    @PatchMapping("/{id}/delete")
    @Operation(summary = "Logical Delete Ubigeo")
    public Mono<Ubigeo> delete(@PathVariable String id) {
        return ubigeoService.delete(id);
    }

    @PatchMapping("/{id}/restore")
    @Operation(summary = "Logical Restore Ubigeo")
    public Mono<Ubigeo> restore(@PathVariable String id) {
        return ubigeoService.restore(id);
    }

    private <T> Mono<T> notFound(String message) {
        return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, message));
    }
}