package pe.edu.vallegrande.losQueensAgro.service;

import pe.edu.vallegrande.losQueensAgro.model.Ubigeo;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface UbigeoService {
    Flux<Ubigeo> findAll();
    Mono<Ubigeo> findById(String id);
    Mono<Ubigeo> findByCode(String code);
    Flux<Ubigeo> findByRegion(String region);
    Flux<Ubigeo> findByRegionAndProvince(String region, String province);
    Flux<Ubigeo> findByRegionAndProvinceAndDistrict(String region, String province, String district);
}
