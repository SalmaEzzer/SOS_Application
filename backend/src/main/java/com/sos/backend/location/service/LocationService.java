package com.sos.backend.location.service;

import com.sos.backend.location.dto.CityView;
import com.sos.backend.location.dto.RegionView;
import com.sos.backend.location.entity.City;
import com.sos.backend.location.entity.Region;
import com.sos.backend.location.repository.CityRepository;
import com.sos.backend.location.repository.RegionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class LocationService {

    private final CityRepository cityRepository;
    private final RegionRepository regionRepository;

    public LocationService(CityRepository cityRepository, RegionRepository regionRepository) {
        this.cityRepository = cityRepository;
        this.regionRepository = regionRepository;
    }

    public Map<UUID, CityView> findPublicCitiesByIds(Collection<UUID> cityIds, String locale) {
        if (cityIds == null || cityIds.isEmpty()) return Map.of();
        List<City> cities = cityRepository.findAllById(cityIds);
        return cities.stream().collect(Collectors.toMap(
                City::getId,
                city -> {
                    Region region = regionRepository.findById(city.getRegionId()).orElse(null);
                    RegionView regView = region != null ? new RegionView(region.getId(), region.getCode(), region.getCode()) : null;
                    return new CityView(city.getId(), city.getCode(), city.getCode(), regView);
                }
        ));
    }
}
