package com.sos.backend.nearby;

import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.common.SupportedLocale;
import com.sos.backend.location.dto.NearbySearchQuery;
import com.sos.backend.resource.dto.ResourceSummary;
import com.sos.backend.resource.service.PublicResourceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NearbyService {
    private final NearbyRanking ranking;
    private final PublicResourceService catalogue;

    public NearbyService(NearbyRanking ranking, PublicResourceService catalogue) {
        this.ranking = ranking;
        this.catalogue = catalogue;
    }

    // Count, page and hydration must see the same public catalogue.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<ResourceSummary> search(NearbySearchQuery query, SupportedLocale locale) {
        var result = ranking.search(query, locale);
        var content = catalogue.mapToResourceSummaries(result.resources(), result.distances(), locale);
        int pages = Math.toIntExact(Math.ceilDiv(result.total(), query.size()));
        return new PageResponse<>(content, new PageMetadata(query.page(), query.size(), result.total(),
                pages, (long) query.page() + 1 < pages));
    }
}
