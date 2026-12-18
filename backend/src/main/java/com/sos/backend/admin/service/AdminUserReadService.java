package com.sos.backend.admin.service;

import com.sos.backend.admin.dto.AdminUserResponse;
import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.exception.ApiException;
import com.sos.backend.user.entity.User;
import com.sos.backend.user.entity.UserStatus;
import com.sos.backend.user.repository.UserRepository;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminUserReadService {
    private final UserRepository users;

    public AdminUserReadService(UserRepository users) { this.users = users; }

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> list(UserStatus status, String query,
            int page, int size, String sort) {
        String[] parts = (sort == null ? "createdAt,desc" : sort).split(",", -1);
        if (parts.length != 2 || !java.util.Set.of("createdAt", "status").contains(parts[0])
                || !java.util.Set.of("asc", "desc").contains(parts[1])) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Le tri demandé n'est pas valide.");
        }
        Sort.Direction direction = Sort.Direction.fromString(parts[1]);
        Sort safeSort = Sort.by(direction, parts[0]).and(Sort.by(Sort.Direction.ASC, "id"));
        Specification<User> specification = (root, criteria, builder) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (status != null) predicates.add(builder.equal(root.get("status"), status));
            if (query != null && !query.isBlank()) {
                String pattern = "%" + query.strip().toLowerCase(Locale.ROOT) + "%";
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("email")), pattern),
                        builder.like(builder.lower(root.get("displayName")), pattern)));
            }
            return builder.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        Page<AdminUserResponse> result = users.findAll(specification, PageRequest.of(page, size, safeSort))
                .map(AdminUserResponse::from);
        return new PageResponse<>(result.getContent(), new PageMetadata(result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.hasNext()));
    }

    @Transactional(readOnly = true)
    public AdminUserResponse get(UUID userId) {
        User user = users.findById(userId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "Utilisateur introuvable."));
        return AdminUserResponse.from(user);
    }
}
