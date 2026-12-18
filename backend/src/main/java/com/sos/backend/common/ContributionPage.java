package com.sos.backend.common;

import com.sos.backend.exception.ApiException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

/** Validate before Spring Data can silently normalize invalid paging parameters. */
public final class ContributionPage {
    private ContributionPage() {}

    public static PageRequest parse(int page, int size, String sort, String timeField) {
        if (page < 0 || size < 1 || size > 50 || (long) page * size > Integer.MAX_VALUE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Pagination invalide.");
        }
        String order = sort == null ? timeField + ",desc" : sort;
        String[] parts = order.split(",", -1);
        if (parts.length != 2 || !(parts[0].equals(timeField) || parts[0].equals("updatedAt"))
                || !(parts[1].equals("asc") || parts[1].equals("desc"))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tri invalide.");
        }
        return PageRequest.of(page, size, Sort.by(Sort.Direction.fromString(parts[1]), parts[0]));
    }
}
