package pe.edu.vallegrande.losQueensAgro.rest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.web.bind.annotation.*;
import pe.edu.vallegrande.losQueensAgro.model.Person;
import pe.edu.vallegrande.losQueensAgro.service.PersonService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@CrossOrigin(origins = "*")
@RestController
@RequestMapping("/api/person")
@Tag(name = "Person API", description = "Endpoints para gestionar personas con Mongo Reactive")
public class PersonController {

    private final PersonService personService;

    @Autowired
    public PersonController(PersonService personService) {
        this.personService = personService;
    }

    @GetMapping
    @Operation(summary = "Get All Person")
    public Flux<Person> findAll() {
        return personService.findAll();
    }

    @GetMapping("/state/{state}")
    @Operation(summary = "Get Person By STATE")
    public Flux<Person> findBystate(@PathVariable String state) {
        return personService.findByState(state);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get Person By ID")
    public Mono<ResponseEntity<Person>> findById(@PathVariable String id) {
        return personService.findById(id)
                .map(ResponseEntity::ok)
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }

    @PostMapping("/save")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Save Person")
    public Mono<Person> save(@Valid @RequestBody Person person) {
        return personService.save(person);
    }

    @PutMapping("/update/{id}")
    @Operation(summary = "Update Person")
    public Mono<Person> update(@PathVariable String id, @Valid @RequestBody Person person) {
        return personService.update(id, person);
    }

    @PatchMapping("/delete/{id}")
    @Operation(summary = "Logical Delete Person")
    public Mono<Person> delete(@PathVariable String id) {
        return personService.delete(id);
    }

    @PatchMapping("/restore/{id}")
    @Operation(summary = "Logical Restore Person")
    public Mono<Person> restore(@PathVariable String id) {
        return personService.restore(id);
    }

    // POST /api/person/import - Importar CSV hacia MongoDB
    @Operation(
        summary = "Importar personas desde CSV",
        description = "Importa personas desde un archivo CSV. Encabezado obligatorio: ubigeoCode,name,lastName,documentType,documentNumber,phone,email,role,street,password,state"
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
        return personService.importFromCsv(file)
                .map(count -> ResponseEntity.ok("Se importaron " + count + " personas en MongoDB"));
    }

    @GetMapping("/export/excel")
    @Operation(summary = "Exportar personas a Excel")
    public Mono<ResponseEntity<byte[]>> exportExcel(
            @RequestParam(defaultValue = "T") String state) {
        return personService.exportExcel(state)
                .map(bytes -> attachment(
                        bytes,
                        "personas.xlsx",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
    }

    @GetMapping("/export/pdf")
    @Operation(summary = "Exportar personas a PDF")
    public Mono<ResponseEntity<byte[]>> exportPdf(
            @RequestParam(defaultValue = "T") String state) {
        return personService.exportPdf(state)
                .map(bytes -> attachment(bytes, "personas.pdf", MediaType.APPLICATION_PDF_VALUE));
    }

    private ResponseEntity<byte[]> attachment(byte[] bytes, String filename, String contentType) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(contentType));
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        headers.setContentLength(bytes.length);
        return ResponseEntity.ok().headers(headers).body(bytes);
    }
}
