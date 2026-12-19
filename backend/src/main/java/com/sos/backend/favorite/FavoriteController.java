package com.sos.backend.favorite;

import com.sos.backend.common.*;
import com.sos.backend.exception.ApiException;
import com.sos.backend.resource.dto.ResourceSummary;
import com.sos.backend.resource.repository.ResourceRepository;
import com.sos.backend.resource.service.PublicResourceService;
import com.sos.backend.security.AuthPrincipal;
import java.util.*;
import java.time.OffsetDateTime;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/favorites")
@Transactional
public class FavoriteController {
    private final ResourceRepository resources;
    private final PublicResourceService service;
    private final JdbcTemplate db;

    public FavoriteController(ResourceRepository resources, PublicResourceService service, JdbcTemplate db) {
        this.resources = resources;
        this.service = service;
        this.db = db;
    }

    @GetMapping
    public PageResponse<ResourceSummary> list(@AuthenticationPrincipal AuthPrincipal owner,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size,
            @RequestParam(defaultValue="updatedAt,desc") String sort,
            @RequestHeader(value="Accept-Language", defaultValue="fr-MA") String language) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE ||
                !sort.matches("(updatedAt|id),(asc|desc)")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Pagination invalide.");
        }
        var spec = PublicResourceService.publicVisibilitySpec().and((root, query, cb) -> {
            var ids = query.subquery(UUID.class);
            var favorite = ids.from(Favorite.class);
            ids.select(favorite.get("id").get("resource"))
               .where(cb.equal(favorite.get("id").get("user"), owner.userId()));
            return root.get("id").in(ids);
        });
        var order = Sort.by(Sort.Direction.fromString(sort.split(",")[1]), sort.split(",")[0]);
        if (!sort.startsWith("id,")) order = order.and(Sort.by("id"));
        var result = resources.findAll(spec, PageRequest.of(page, size, order));
        var locale = SupportedLocale.fromLanguageTag(language);
        var items = service.mapToResourceSummaries(result.getContent(), Map.of(), locale);
        return new PageResponse<>(items, new PageMetadata(page, size, result.getTotalElements(),
                result.getTotalPages(), result.hasNext()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> add(@AuthenticationPrincipal AuthPrincipal owner, @PathVariable UUID id) {
        if (!resources.exists(PublicResourceService.publicVisibilitySpec()
                .and((root, query, cb) -> cb.equal(root.get("id"), id)))) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Ressource indisponible.");
        }
        var dates = db.queryForList("insert into sos.favorites(user_id,resource_id) values (?,?) " +
                "on conflict do nothing returning created_at", OffsetDateTime.class, owner.userId(), id);
        if (dates.isEmpty()) return ResponseEntity.ok().build();
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("resourceId", id, "createdAt", dates.get(0)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal AuthPrincipal owner, @PathVariable UUID id) {
        db.update("delete from sos.favorites where user_id=? and resource_id=?", owner.userId(), id);
    }
}
