package com.sos.backend.report.service;

import com.sos.backend.common.PageResponse;
import com.sos.backend.exception.ApiException;
import com.sos.backend.report.dto.ReportCreateRequest;
import com.sos.backend.report.dto.ReportReceipt;
import com.sos.backend.report.dto.ReportReviewRequest;
import com.sos.backend.report.dto.ReportTargetType;
import com.sos.backend.report.dto.ReportView;
import com.sos.backend.report.entity.Report;
import com.sos.backend.report.entity.ReportStatus;
import com.sos.backend.report.entity.ReportStatusHistory;
import com.sos.backend.report.entity.ReportType;
import com.sos.backend.report.mapper.ReportMapper;
import com.sos.backend.report.repository.ReportRepository;
import com.sos.backend.report.repository.ReportStatusHistoryRepository;
import com.sos.backend.security.AuthPrincipal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
    private static final int MAX_PAGE_SIZE = 50;
    private static final List<String> SORT_FIELDS = List.of("createdAt", "updatedAt");

    private final ReportRepository reports;
    private final ReportStatusHistoryRepository history;
    private final ReportMapper mapper;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public ReportService(ReportRepository reports, ReportStatusHistoryRepository history,
            ReportMapper mapper, JdbcTemplate jdbc, Clock clock) {
        this.reports = reports;
        this.history = history;
        this.mapper = mapper;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional
    public ReportReceipt createReport(AuthPrincipal principal, ReportCreateRequest request) {
        requirePrincipal(principal);
        if (request == null || request.target() == null || request.target().targetType() == null
                || request.target().id() == null || request.reportType() == null) {
            throw badRequest("La cible et le type du signalement sont obligatoires.");
        }
        if (request.description() != null && request.description().length() > 4000) {
            throw badRequest("La description ne peut pas dépasser 4000 caractères.");
        }

        UUID resourceId = null;
        UUID emergencyContactId = null;
        if (request.target().targetType() == ReportTargetType.RESOURCE) {
            resourceId = request.target().id();
            requireTargetExists("sos.resources", resourceId);
        } else if (request.target().targetType() == ReportTargetType.EMERGENCY_CONTACT) {
            emergencyContactId = request.target().id();
            requireTargetExists("sos.emergency_contacts", emergencyContactId);
        } else {
            throw badRequest("Le type de cible du signalement est invalide.");
        }

        Instant now = clock.instant();
        Report report = new Report(principal.userId(), resourceId, emergencyContactId,
                request.reportType(), request.description(), now);
        reports.save(report);
        history.save(new ReportStatusHistory(report.getId(), null, ReportStatus.OPEN,
                principal.userId(), now, null));
        return mapper.toReceipt(report);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReportView> getMyReports(AuthPrincipal principal, ReportStatus status,
            Pageable requestedPage) {
        requirePrincipal(principal);
        Pageable page = safePageable(requestedPage);
        Page<Report> result = status == null
                ? reports.findAllByReportedByUserId(principal.userId(), page)
                : reports.findAllByReportedByUserIdAndStatus(principal.userId(), status, page);
        return mapper.toPageResponse(result);
    }

    @Transactional(readOnly = true)
    public ReportView getReport(AuthPrincipal principal, UUID reportId) {
        requirePrincipal(principal);
        Report report = reports.findById(reportId).orElseThrow(ReportService::notFound);
        if (!isAdmin(principal) && !report.getReportedByUserId().equals(principal.userId())) {
            throw notFound();
        }
        return mapper.toView(report);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReportView> getAdminReports(AuthPrincipal principal, ReportStatus status,
            ReportType reportType, Pageable requestedPage) {
        requireAdmin(principal);
        Page<Report> result = reports.findForAdminQueue(status, reportType, safePageable(requestedPage));
        return mapper.toPageResponse(result);
    }

    @Transactional
    public ReportView reviewReport(AuthPrincipal principal, UUID reportId, ReportReviewRequest request) {
        requireAdmin(principal);
        validateReviewRequest(request);

        Report report = reports.findByIdForUpdate(reportId).orElseThrow(ReportService::notFound);
        ReportStatus previousStatus = report.getStatus();
        Instant now = clock.instant();
        try {
            report.transitionTo(request.status(), request.resolutionNote(), now);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw ApiException.conflict("Cette transition de statut n'est pas autorisée.");
        }
        history.save(new ReportStatusHistory(report.getId(), previousStatus, request.status(),
                principal.userId(), now, request.resolutionNote()));
        return mapper.toView(report);
    }

    private void requireTargetExists(String table, UUID targetId) {
        // The table name is chosen only from the fixed enum cases above, never from client input.
        Boolean exists = jdbc.queryForObject("select exists (select 1 from " + table + " where id = ?)",
                Boolean.class, targetId);
        if (!Boolean.TRUE.equals(exists)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "La cible du signalement n'existe pas.");
        }
    }

    private static void validateReviewRequest(ReportReviewRequest request) {
        if (request == null || request.status() == null) {
            throw badRequest("Le statut demandé est obligatoire.");
        }
        String note = request.resolutionNote();
        if (request.status() == ReportStatus.IN_REVIEW) {
            if (note != null) throw badRequest("resolutionNote est interdite pour IN_REVIEW.");
            return;
        }
        if (request.status() == ReportStatus.OPEN) {
            throw badRequest("OPEN ne peut pas être demandé lors d'un traitement.");
        }
        if (note == null || note.isBlank()) {
            throw badRequest("Une note de résolution est obligatoire pour RESOLVED ou DISMISSED.");
        }
        if (note.length() > 2000) {
            throw badRequest("La note de résolution ne peut pas dépasser 2000 caractères.");
        }
    }

    private static void requirePrincipal(AuthPrincipal principal) {
        if (principal == null || principal.userId() == null) throw ApiException.unauthorized();
    }

    private static void requireAdmin(AuthPrincipal principal) {
        requirePrincipal(principal);
        if (!isAdmin(principal)) throw ApiException.forbidden();
    }

    private static boolean isAdmin(AuthPrincipal principal) {
        return principal.roles() != null && principal.roles().contains("ADMIN");
    }

    private static Pageable safePageable(Pageable requested) {
        int page = requested == null || requested.isUnpaged() ? 0 : Math.max(0, requested.getPageNumber());
        int size = requested == null || requested.isUnpaged() ? 20
                : Math.min(MAX_PAGE_SIZE, Math.max(1, requested.getPageSize()));
        Sort sort = requested == null ? Sort.unsorted() : requested.getSort();
        List<Sort.Order> orders = sort.stream()
                .filter(order -> SORT_FIELDS.contains(order.getProperty())).toList();
        return PageRequest.of(page, size, orders.isEmpty()
                ? Sort.by(Sort.Order.desc("createdAt")) : Sort.by(orders));
    }

    private static ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "Le signalement demandé n'existe pas.");
    }
}
