package pe.edu.vallegrande.losQueensAgro.rest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.vallegrande.losQueensAgro.model.Ubigeo;
import pe.edu.vallegrande.losQueensAgro.service.PersonService;
import pe.edu.vallegrande.losQueensAgro.service.SupplierService;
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
    private final PersonService personService;
    private final SupplierService supplierService;

    @GetMapping
    @Operation(summary = "Get All Ubigeo")
    public Flux<Ubigeo> findAll() {
        return ubigeoService.findAll();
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

    @GetMapping("/region/{region}")
    @Operation(summary = "Get Ubigeo By Region")
    public Flux<Ubigeo> findByRegion(@PathVariable String region) {
        return ubigeoService.findByRegion(region);
    }

    @GetMapping("/region/{region}/province/{province}")
    @Operation(summary = "Get Ubigeo By Region And Province")
    public Flux<Ubigeo> findByRegionAndProvince(
            @PathVariable String region,
            @PathVariable String province) {
        return ubigeoService.findByRegionAndProvince(region, province);
    }

    @GetMapping("/person/{personId}")
    @Operation(summary = "Get Person Ubigeo")
    public Mono<Ubigeo> findPersonUbigeo(@PathVariable String personId) {
        return personService.findById(personId)
                .filter(person -> person.getUbigeoCode() != null && !person.getUbigeoCode().isBlank())
                .flatMap(person -> ubigeoService.findByCode(person.getUbigeoCode()))
                .switchIfEmpty(notFound("Persona o ubigeo no encontrado"));
    }

    @GetMapping("/supplier/{supplierId}")
    @Operation(summary = "Get Supplier Ubigeo")
    public Mono<Ubigeo> findSupplierUbigeo(@PathVariable String supplierId) {
        return supplierService.findById(supplierId)
                .filter(supplier -> supplier.getUbigeoCode() != null && !supplier.getUbigeoCode().isBlank())
                .flatMap(supplier -> ubigeoService.findByCode(supplier.getUbigeoCode()))
                .switchIfEmpty(notFound("Proveedor o ubigeo no encontrado"));
    }

    private <T> Mono<T> notFound(String message) {
        return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, message));
    }
}
