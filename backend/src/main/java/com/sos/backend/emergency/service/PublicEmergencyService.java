package com.sos.backend.emergency.service;

import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.emergency.dto.EmergencyContactView;
import com.sos.backend.emergency.dto.EmergencyServiceView;
import com.sos.backend.emergency.repository.EmergencyRepository;
import com.sos.backend.emergency.repository.EmergencyRepository.ContactRow;
import com.sos.backend.location.dto.CityView;
import com.sos.backend.location.dto.RegionView;
import com.sos.backend.exception.ApiException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PublicEmergencyService {
    private final EmergencyRepository repository;

    public PublicEmergencyService(EmergencyRepository repository) {
        this.repository = repository;
    }

    public record Localized<T>(T body, String languages) {}

    public String locale(String query, String header) {
        String tag = query != null ? query : header;
        try {
            return (tag == null ? SupportedLocale.FR_MA : SupportedLocale.fromLanguageTag(tag)).languageTag();
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Locale non prise en charge.");
        }
    }

    public Localized<List<EmergencyServiceView>> services(String locale) {
        var rows = repository.services(locale);
        var body = rows.stream().map(s -> new EmergencyServiceView(s.id(), s.code(), s.name(), s.description())).toList();
        return new Localized<>(body, languages(rows.stream().map(EmergencyRepository.ServiceRow::language), locale));
    }

    public Localized<EmergencyContactView> contact(UUID id, String locale) {
        var row = repository.contact(id, locale)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Contact introuvable."));
        return new Localized<>(view(row), languages(tags(row), locale));
    }

    public Localized<PageResponse<EmergencyContactView>> contacts(UUID region, UUID city, UUID service,
            String locale, int page, int size, String sort) {
        if (region == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Région obligatoire.");
        if (page < 0 || size < 1 || size > 50 || (long) page * size > Integer.MAX_VALUE
                || !sort.matches("(validUntil|createdAt),(asc|desc)")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Pagination ou tri invalide.");
        }
        var parts = sort.split(",");
        var request = PageRequest.of(page, size, Sort.by(Sort.Direction.fromString(parts[1]), parts[0]));
        var rows = repository.contacts(region, city, service, locale, request);
        var metadata = new PageMetadata(page, size, rows.getTotalElements(), rows.getTotalPages(), rows.hasNext());
        var body = new PageResponse<>(rows.stream().map(this::view).toList(), metadata);
        return new Localized<>(body, languages(rows.stream().flatMap(this::tags), locale));
    }

    private Stream<String> tags(ContactRow row) {
        return Stream.of(row.serviceLanguage(), row.regionLanguage(), row.cityLanguage()).filter(Objects::nonNull);
    }

    private String languages(Stream<String> tags, String fallback) {
        var values = tags.distinct().toList();
        return values.isEmpty() ? fallback : String.join(", ", values);
    }

    private EmergencyContactView view(ContactRow row) {
        var service = new EmergencyServiceView(row.serviceId(), row.serviceCode(), row.serviceName(), row.description());
        var region = new RegionView(row.regionId(), row.regionCode(), row.regionName());
        var city = row.cityId() == null ? null : new CityView(row.cityId(), row.cityCode(), row.cityName(), region);
        var source = new EmergencyContactView.Source(row.source(), row.authority(), row.url());
        return new EmergencyContactView(row.id(), service, region, city, row.phone(), row.publication(),
                row.verification(), row.verifiedAt(), row.validUntil(), source);
    }
}
