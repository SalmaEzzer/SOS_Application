package com.sos.backend.location.service;

import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.exception.ApiException;
import com.sos.backend.location.dto.*;
import com.sos.backend.location.repository.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@Transactional(readOnly = true)
public class AdminLocationService {
    private static final Logger LOG = LoggerFactory.getLogger(AdminLocationService.class);
    private final RegionRepository regions;
    private final CityRepository cities;
    private final LocationWriter writer;

    public AdminLocationService(RegionRepository regions, CityRepository cities, LocationWriter writer) {
        this.regions = regions;
        this.cities = cities;
        this.writer = writer;
    }

    public record AdminCityWithRegion(AdminLocationView city, AdminLocationView region) {}

    public Map<UUID, AdminCityWithRegion> findAdminCitiesByIds(Collection<UUID> cityIds) {
        if (cityIds.isEmpty()) return Map.of();
        var rows = cities.adminByIds(Set.copyOf(cityIds));
        if (rows.isEmpty()) return Map.of();
        var parents = rows.stream().map(AdminLocationRow::getRegionId).collect(Collectors.toSet());
        var byId = regions.adminByIds(parents).stream()
                .collect(Collectors.toMap(AdminLocationRow::getId, row -> row));
        return rows.stream().filter(row -> byId.containsKey(row.getRegionId()))
                .collect(Collectors.toUnmodifiableMap(AdminLocationRow::getId,
                        row -> new AdminCityWithRegion(view(row), view(byId.get(row.getRegionId())))));
    }

    public PageResponse<AdminLocationView> regions(int page, int size, String sort) {
        return response(regions.listAdmin(pagination(page, size, sort)));
    }

    public PageResponse<AdminLocationView> cities(UUID regionId, Boolean active, int page, int size, String sort) {
        return response(cities.listAdmin(regionId, active, pagination(page, size, sort)));
    }

    @Transactional
    public AdminLocationView region(UUID actor, UUID id, AdminRegionWriteRequest request) {
        var names = validate(id, request.code(), request.isActive(), request.translations(), false);
        UUID key = writer.region(id, clean(request.code()), request.isActive(), names);
        var result = view(regions.adminById(key));
        audit(actor, "region", id == null, result);
        return result;
    }

    @Transactional
    public AdminLocationView city(UUID actor, UUID id, AdminCityWriteRequest request) {
        var names = validate(id, request.code(), request.isActive(), request.translations(), request.regionId() != null);
        if (id == null && request.regionId() == null) throw invalid("Région obligatoire.");
        if (request.regionId() != null && !regions.existsById(request.regionId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Région introuvable.");
        }
        UUID key = writer.city(id, request.regionId(), clean(request.code()), request.isActive(), names);
        var result = view(cities.adminById(key));
        audit(actor, "city", id == null, result);
        return result;
    }

    private List<LocationTranslation> validate(UUID id, String code, Boolean active,
            List<LocationTranslation> names, boolean move) {
        if (id == null && (code == null || names == null)) throw invalid("Code et traductions obligatoires.");
        if (code == null && active == null && names == null && !move) throw invalid("Modification vide.");
        if (code != null && code.isBlank()) throw invalid("Code vide.");
        if (names == null) return List.of();
        if (names.stream().map(LocationTranslation::locale).distinct().count() != names.size()) {
            throw invalid("Langue en double.");
        }
        return names;
    }

    private String clean(String code) {
        return code == null ? null : code.strip();
    }

    private ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    private PageRequest pagination(int page, int size, String sort) {
        if (page < 0 || size < 1 || size > 50 || (long) page * size > Integer.MAX_VALUE
                || !sort.matches("(name|code),(asc|desc)")) {
            throw invalid("Pagination ou tri invalide.");
        }
        var parts = sort.split(",");
        return PageRequest.of(page, size, Sort.by(Sort.Direction.fromString(parts[1]), parts[0]).and(Sort.by("id")));
    }

    private PageResponse<AdminLocationView> response(Page<AdminLocationRow> rows) {
        var meta = new PageMetadata(rows.getNumber(), rows.getSize(), rows.getTotalElements(),
                rows.getTotalPages(), rows.hasNext());
        return new PageResponse<>(rows.stream().map(this::view).toList(), meta);
    }

    private AdminLocationView view(AdminLocationRow row) {
        var names = new ArrayList<LocationTranslation>();
        if (row.getFrench() != null) names.add(new LocationTranslation(SupportedLocale.FR_MA, row.getFrench()));
        if (row.getArabic() != null) names.add(new LocationTranslation(SupportedLocale.AR_MA, row.getArabic()));
        return new AdminLocationView(row.getId(), row.getCode(), row.getActive(), names, row.getRegionId());
    }

    private void audit(UUID actor, String type, boolean created, AdminLocationView result) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                LOG.info("location actor={} action={} type={} id={} active={}",
                        actor, created ? "create" : "update", type, result.id(), result.isActive());
            }
        });
    }
}
