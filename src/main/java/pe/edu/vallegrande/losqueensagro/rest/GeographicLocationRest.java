package pe.edu.vallegrande.losqueensagro.rest;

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
import pe.edu.vallegrande.losqueensagro.model.GeographicLocation;
import pe.edu.vallegrande.losqueensagro.service.GeographicLocationService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/api/ubigeo")
@Tag(name = "ubigeo-controller", description = "Endpoints de consulta de ubigeos")
@RequiredArgsConstructor
public class GeographicLocationRest {

    private final GeographicLocationService geographicLocationService;

    @GetMapping
    @Operation(summary = "Get All Ubigeo")
    public Flux<GeographicLocation> findAll() {
        return geographicLocationService.findAll();
    }

    // GET /api/ubigeo/export - Descargar ubigeos como CSV
    @GetMapping(value = "/export", produces = "text/csv")
    public Mono<ResponseEntity<String>> exportToCsv() {
        return geographicLocationService.exportToCsv()
                .map(csv -> ResponseEntity.ok()
                        .header(HttpHeaders.CONTENT_DISPOSITION,
                                "attachment; filename=ubigeo.csv")
                        .contentType(MediaType.parseMediaType("text/csv"))
                        .body(csv));
    }

    // GET /api/ubigeo/export/excel - Descargar ubigeos como Excel
    @GetMapping("/export/excel")
    public Mono<ResponseEntity<byte[]>> exportToExcel() {
        return geographicLocationService.exportToExcel()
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
        return geographicLocationService.exportToPdf()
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
        return geographicLocationService.importFromCsv(file)
                .map(ResponseEntity::ok);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get Ubigeo By ID")
    public Mono<GeographicLocation> findById(@PathVariable String id) {
        return geographicLocationService.findById(id)
                .switchIfEmpty(notFound("Ubigeo no encontrado"));
    }

    @GetMapping("/code/{code}")
    @Operation(summary = "Get Ubigeo By Code")
    public Mono<GeographicLocation> findByCode(@PathVariable String code) {
        return geographicLocationService.findByCode(code)
                .switchIfEmpty(notFound("Ubigeo no encontrado"));
    }

    @GetMapping("/state/{state}")
    @Operation(summary = "Get Ubigeo By State")
    public Flux<GeographicLocation> findByState(@PathVariable String state) {
        return geographicLocationService.findByState(state);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create Ubigeo")
    public Mono<GeographicLocation> create(@Valid @RequestBody GeographicLocation geographicLocation) {
        return geographicLocationService.create(geographicLocation);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update Ubigeo")
    public Mono<GeographicLocation> update(@PathVariable String id, @Valid @RequestBody GeographicLocation geographicLocation) {
        return geographicLocationService.update(id, geographicLocation);
    }

    @PatchMapping("/{id}/delete")
    @Operation(summary = "Logical Delete Ubigeo")
    public Mono<GeographicLocation> delete(@PathVariable String id) {
        return geographicLocationService.delete(id);
    }

    @PatchMapping("/{id}/restore")
    @Operation(summary = "Logical Restore Ubigeo")
    public Mono<GeographicLocation> restore(@PathVariable String id) {
        return geographicLocationService.restore(id);
    }

    private <T> Mono<T> notFound(String message) {
        return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, message));
    }
}