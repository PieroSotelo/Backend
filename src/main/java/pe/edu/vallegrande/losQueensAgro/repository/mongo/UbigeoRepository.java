package pe.edu.vallegrande.losQueensAgro.repository.mongo;

import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import pe.edu.vallegrande.losQueensAgro.model.Ubigeo;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface UbigeoRepository extends ReactiveMongoRepository<Ubigeo, String> {
    Mono<Ubigeo> findByCode(String code);
    Flux<Ubigeo> findByRegion(String region);
    Flux<Ubigeo> findByRegionAndProvince(String region, String province);
    Flux<Ubigeo> findByRegionAndProvinceAndDistrict(String region, String province, String district);
}
