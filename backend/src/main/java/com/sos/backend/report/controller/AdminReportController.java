package com.sos.backend.report.controller;

import com.sos.backend.common.ContributionPage;
import com.sos.backend.common.PageResponse;
import com.sos.backend.report.dto.ReportReviewRequest;
import com.sos.backend.report.dto.ReportView;
import com.sos.backend.report.entity.ReportStatus;
import com.sos.backend.report.entity.ReportType;
import com.sos.backend.report.service.ReportService;
import com.sos.backend.security.AuthPrincipal;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/reports")
@SecurityRequirement(name = "bearerAuth")
public class AdminReportController {
    private final ReportService reports;

    public AdminReportController(ReportService reports) { this.reports = reports; }

    @GetMapping
    public PageResponse<ReportView> list(
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(required = false) ReportType reportType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        var pageable = ContributionPage.parse(page, size, sort, "createdAt");
        return reports.getAdminReports(principal, status, reportType, pageable);
    }

    @PostMapping("/{reportId}/review")
    public ReportView review(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PathVariable UUID reportId,
            @Valid @RequestBody ReportReviewRequest request) {
        return reports.reviewReport(principal, reportId, request);
    }
}
