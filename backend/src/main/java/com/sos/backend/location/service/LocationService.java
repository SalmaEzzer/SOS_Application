package com.sos.backend.location.service;

import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.exception.ApiException;
import com.sos.backend.location.dto.CityView;
import com.sos.backend.location.dto.RegionView;
import com.sos.backend.location.repository.CityRepository;
import com.sos.backend.location.repository.LocalizedRow;
import com.sos.backend.location.repository.RegionRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class LocationService {
    private final RegionRepository regions;
    private final CityRepository cities;

    public LocationService(RegionRepository regions, CityRepository cities) {
        this.regions = regions;
        this.cities = cities;
    }

    public record Localized<T>(T body, String language) {}

    public Map<UUID, CityView> findPublicCitiesByIds(Collection<UUID> cityIds, String locale) {
        if (cityIds.isEmpty()) return Map.of();
        var rows = cities.activeByIds(Set.copyOf(cityIds), locale);
        if (rows.isEmpty()) return Map.of();
        var parents = rows.stream().map(CityRepository.CityRow::getRegionId).collect(Collectors.toSet());
        var byId = regions.activeByIds(parents, locale).stream()
                .collect(Collectors.toMap(LocalizedRow::getId, row -> row));
        return rows.stream().filter(row -> byId.containsKey(row.getRegionId()))
                .collect(Collectors.toUnmodifiableMap(CityRepository.CityRow::getId,
                        row -> cityView(row, byId.get(row.getRegionId()))));
    }

    public Localized<List<RegionView>> regions(String locale) {
        var rows = regions.listActive(locale);
        return new Localized<>(rows.stream().map(this::regionView).toList(),
                languages(rows.stream(), locale));
    }

    public Localized<PageResponse<CityView>> cities(UUID regionId, String locale, int page, int size, String sort) {
        if (page < 0 || size < 1 || size > 50 || (long) page * size > Integer.MAX_VALUE
                || !sort.matches("(name|code),(asc|desc)")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Pagination ou tri invalide.");
        }
        var region = activeRegion(regionId, locale);
        String[] parts = sort.split(",");
        var order = Sort.by(Sort.Direction.fromString(parts[1]), parts[0]).and(Sort.by("id"));
        var rows = cities.listActive(regionId, locale, PageRequest.of(page, size, order));
        var content = rows.stream().map(row -> cityView(row, region)).toList();
        var metadata = new PageMetadata(page, size, rows.getTotalElements(), rows.getTotalPages(), rows.hasNext());
        return new Localized<>(new PageResponse<>(content, metadata),
                languages(Stream.concat(Stream.of(region), rows.stream()), locale));
    }

    public Localized<CityView> city(UUID id, String locale) {
        var city = cities.findActive(id, locale).orElseThrow(this::notFound);
        var region = activeRegion(city.getRegionId(), locale);
        return new Localized<>(cityView(city, region), languages(Stream.of(city, region), locale));
    }

    private LocalizedRow activeRegion(UUID id, String locale) {
        return regions.findActive(id, locale).orElseThrow(this::notFound);
    }

    private ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Lieu introuvable.");
    }

    private String languages(Stream<? extends LocalizedRow> rows, String fallback) {
        var tags = rows.map(LocalizedRow::getLanguage).distinct().toList();
        return tags.isEmpty() ? fallback : String.join(", ", tags);
    }

    private RegionView regionView(LocalizedRow row) {
        return new RegionView(row.getId(), row.getCode(), row.getName());
    }

    private CityView cityView(LocalizedRow row, LocalizedRow region) {
        return new CityView(row.getId(), row.getCode(), row.getName(), regionView(region));
    }
}
