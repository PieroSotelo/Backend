package pe.edu.vallegrande.losQueensAgro.rest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.web.bind.annotation.*;
import pe.edu.vallegrande.losQueensAgro.dto.ImportResultDto;
import pe.edu.vallegrande.losQueensAgro.model.Supplier;
import pe.edu.vallegrande.losQueensAgro.service.SupplierService;
import pe.edu.vallegrande.losQueensAgro.service.supplier.SupplierExportService;
import pe.edu.vallegrande.losQueensAgro.service.supplier.SupplierImportService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Controlador REST para el maestro Supplier.
 * Incluye CRUD existente + endpoints de importacion masiva y exportacion.
 */
@Tag(name = "Suppliers", description = "Gestion de proveedores: CRUD, importacion masiva y exportacion")
@RestController
@RequestMapping("/api/suppliers")
@RequiredArgsConstructor
public class SupplierController {

    private final SupplierService supplierService;
    private final SupplierImportService supplierImportService;
    private final SupplierExportService supplierExportService;

    // =========================================================================
    // IMPORTACION MASIVA
    // =========================================================================

    @Operation(
        summary = "Importar proveedores desde Excel o CSV",
        description = "Importa proveedores de forma masiva desde un archivo .xlsx o .csv (max 5 MB). "
                + "Columnas esperadas en orden: commercialName, ruc, phone, email, address, ubigeoCode. "
                + "Fila 1 = encabezados. Las filas con error se omiten y se reportan en la respuesta.",
        requestBody = @RequestBody(
            content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                schema = @Schema(type = "object"))
        ),
        responses = {
            @ApiResponse(responseCode = "200", description = "Importacion procesada"),
            @ApiResponse(responseCode = "400", description = "Archivo invalido, formato incorrecto o mayor a 5 MB")
        }
    )
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<ResponseEntity<ImportResultDto>> importSuppliers(
            @Parameter(description = "Archivo .xlsx o .csv de hasta 5 MB", required = true,
                    content = @Content(mediaType = MediaType.APPLICATION_OCTET_STREAM_VALUE,
                            schema = @Schema(type = "string", format = "binary")))
            @RequestPart("file") FilePart file) {
        return supplierImportService.importFile(file)
                .map(result -> ResponseEntity.ok(result));
    }

    // =========================================================================
    // PLANTILLA DE IMPORTACION
    // =========================================================================

    @Operation(
        summary = "Descargar plantilla de importacion Excel",
        description = "Devuelve un .xlsx con los encabezados correctos y una fila de ejemplo lista para rellenar.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Plantilla generada",
                content = @Content(mediaType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        }
    )
    @GetMapping("/import/template")
    public Mono<ResponseEntity<byte[]>> downloadTemplate() {
        return supplierImportService.generateTemplate()
                .map(bytes -> {
                    HttpHeaders headers = new HttpHeaders();
                    headers.setContentType(MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
                    headers.setContentDisposition(ContentDisposition.attachment()
                            .filename("suppliers-template.xlsx")
                            .build());
                    headers.setContentLength(bytes.length);
                    return ResponseEntity.ok().headers(headers).body(bytes);
                });
    }

    // =========================================================================
    // EXPORTACION EXCEL
    // =========================================================================

    @Operation(
        summary = "Exportar proveedores a Excel",
        description = "Genera un archivo .xlsx con todos los proveedores. "
                + "Parametro opcional ?state=A|I para filtrar por estado.",
        parameters = {
            @Parameter(name = "state", description = "Estado del proveedor: A (activo) o I (inactivo). "
                    + "Si se omite, exporta todos.", required = false,
                schema = @Schema(type = "string", allowableValues = {"A", "I"}))
        },
        responses = {
            @ApiResponse(responseCode = "200", description = "Excel generado",
                content = @Content(mediaType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        }
    )
    @GetMapping("/export/excel")
    public Mono<ResponseEntity<byte[]>> exportExcel(
            @RequestParam(required = false) String state) {
        return supplierExportService.exportToExcel(state)
                .map(bytes -> {
                    HttpHeaders headers = new HttpHeaders();
                    headers.setContentType(MediaType.parseMediaType(
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
                    headers.setContentDisposition(ContentDisposition.attachment()
                            .filename("proveedores.xlsx")
                            .build());
                    headers.setContentLength(bytes.length);
                    return ResponseEntity.ok().headers(headers).body(bytes);
                });
    }

    // =========================================================================
    // EXPORTACION PDF
    // =========================================================================

    @Operation(
        summary = "Exportar proveedores a PDF",
        description = "Genera un PDF A4 horizontal con tabla de proveedores, encabezado verde oscuro, "
                + "filas alternadas y numero de pagina. Parametro opcional ?state=A|I para filtrar.",
        parameters = {
            @Parameter(name = "state", description = "Estado del proveedor: A (activo) o I (inactivo). "
                    + "Si se omite, exporta todos.", required = false,
                schema = @Schema(type = "string", allowableValues = {"A", "I"}))
        },
        responses = {
            @ApiResponse(responseCode = "200", description = "PDF generado",
                content = @Content(mediaType = "application/pdf"))
        }
    )
    @GetMapping("/export/pdf")
    public Mono<ResponseEntity<byte[]>> exportPdf(
            @RequestParam(required = false) String state) {
        return supplierExportService.exportToPdf(state)
                .map(bytes -> {
                    HttpHeaders headers = new HttpHeaders();
                    headers.setContentType(MediaType.APPLICATION_PDF);
                    headers.setContentDisposition(ContentDisposition.attachment()
                            .filename("proveedores.pdf")
                            .build());
                    headers.setContentLength(bytes.length);
                    return ResponseEntity.ok().headers(headers).body(bytes);
                });
    }

    // =========================================================================
    // CRUD EXISTENTE (sin modificaciones)
    // =========================================================================

    @Operation(summary = "Listar todos los proveedores")
    @GetMapping
    public Flux<Supplier> listAll() {
        return supplierService.findAll();
    }

    @Operation(summary = "Listar proveedores por estado")
    @GetMapping("/state/{state}")
    public Flux<Supplier> listByState(@PathVariable String state) {
        return supplierService.findByState(state);
    }

    @Operation(summary = "Obtener proveedor por ID")
    @GetMapping("/{id}")
    public Mono<Supplier> getById(@PathVariable String id) {
        return supplierService.findById(id);
    }

    @Operation(summary = "Crear proveedor")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Supplier> create(
            @Valid @org.springframework.web.bind.annotation.RequestBody Supplier supplier) {
        return supplierService.create(supplier);
    }

    @Operation(summary = "Actualizar proveedor")
    @PutMapping("/{id}")
    public Mono<Supplier> update(
            @PathVariable String id,
            @Valid @org.springframework.web.bind.annotation.RequestBody Supplier supplier) {
        return supplierService.update(id, supplier);
    }

    @Operation(summary = "Eliminar (borrado logico) proveedor")
    @PatchMapping("/{id}/delete")
    public Mono<Supplier> delete(@PathVariable String id) {
        return supplierService.delete(id);
    }

    @Operation(summary = "Restaurar proveedor")
    @PatchMapping("/{id}/restore")
    public Mono<Supplier> restore(@PathVariable String id) {
        return supplierService.restore(id);
    }
}
