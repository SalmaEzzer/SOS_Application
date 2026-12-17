package com.sos.backend.emergency.repository;

import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.emergency.dto.EmergencyAdmin.*;
import com.sos.backend.exception.ApiException;
import jakarta.persistence.EntityManager;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AdminEmergencyQueries {
    private final EntityManager em;

    public AdminEmergencyQueries(EntityManager em) { this.em = em; }

    public PageResponse<Contact> contacts(UUID region, UUID service, Publication pub, Moderation mod,
                                          Verification verification, int page, int size, String sort) {
        Map<String, Object> filters = new LinkedHashMap<>();
        if (region != null) filters.put("regionId", region);
        if (service != null) filters.put("emergencyServiceId", service);
        if (pub != null) filters.put("publicationStatus", pub.name());
        if (mod != null) filters.put("moderationStatus", mod.name());
        if (verification != null) filters.put("verificationStatus", verification.name());
        return list(Contact.class, """
                select e.id, e.phoneNumber, e.publicationStatus, e.moderationStatus, e.verificationStatus, e.validUntil
                """, " from EmergencyContact e", filters, page, size, sort, "(validUntil|createdAt)");
    }

    private <T> PageResponse<T> list(Class<T> type, String projection, String from, Map<String, Object> filters,
                                     int page, int size, String sort, String allowed) {
        long offset = (long) page * size;
        if (page < 0 || size < 1 || size > 50 || offset > Integer.MAX_VALUE || !sort.matches(allowed + ",(asc|desc)")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Pagination ou tri invalide.");
        }
        var scope = new StringBuilder(from).append(" where 1=1");
        filters.keySet().forEach(key -> scope.append(" and e.").append(key).append(" = :").append(key));
        String order = " order by e." + sort.replace(',', ' ') + ", e.id";
        var data = em.createQuery(projection + scope + order, type);
        var count = em.createQuery("select count(e.id)" + scope, Long.class);
        filters.forEach((key, value) -> {
            data.setParameter(key, value);
            count.setParameter(key, value);
        });
        long total = count.getSingleResult();
        var rows = data.setFirstResult((int) offset).setMaxResults(size).getResultList();
        return new PageResponse<>(rows, new PageMetadata(page, size, total,
                Math.toIntExact((total + size - 1) / size), offset + size < total));
    }
}
