package pe.edu.vallegrande.losQueensAgro.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import pe.edu.vallegrande.losQueensAgro.model.Ubigeo;
import pe.edu.vallegrande.losQueensAgro.repository.mongo.UbigeoRepository;
import pe.edu.vallegrande.losQueensAgro.service.UbigeoService;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class UbigeoServiceImpl implements UbigeoService {

    private final UbigeoRepository ubigeoRepository;

    @Override
    public Flux<Ubigeo> findAll() {
        return ubigeoRepository.findAll();
    }

    @Override
    public Mono<Ubigeo> findById(String id) {
        return ubigeoRepository.findById(id);
    }

    @Override
    public Mono<Ubigeo> findByCode(String code) {
        return ubigeoRepository.findByCode(code);
    }

    @Override
    public Flux<Ubigeo> findByRegion(String region) {
        return ubigeoRepository.findByRegion(region);
    }

    @Override
    public Flux<Ubigeo> findByRegionAndProvince(String region, String province) {
        return ubigeoRepository.findByRegionAndProvince(region, province);
    }

    @Override
    public Flux<Ubigeo> findByRegionAndProvinceAndDistrict(String region, String province, String district) {
        return ubigeoRepository.findByRegionAndProvinceAndDistrict(region, province, district);
    }
}
