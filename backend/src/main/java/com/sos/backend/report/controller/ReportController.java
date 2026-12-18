package com.sos.backend.report.controller;

import com.sos.backend.common.ContributionPage;
import com.sos.backend.common.PageResponse;
import com.sos.backend.report.dto.ReportCreateRequest;
import com.sos.backend.report.dto.ReportReceipt;
import com.sos.backend.report.dto.ReportView;
import com.sos.backend.report.entity.ReportStatus;
import com.sos.backend.report.service.ReportService;
import com.sos.backend.security.AuthPrincipal;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
@SecurityRequirement(name = "bearerAuth")
public class ReportController {
    private final ReportService reports;

    public ReportController(ReportService reports) { this.reports = reports; }

    @PostMapping
    public ResponseEntity<ReportReceipt> create(
            @AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody ReportCreateRequest request) {
        ReportReceipt receipt = reports.createReport(principal, request);
        return ResponseEntity.created(URI.create("/api/v1/reports/" + receipt.id())).body(receipt);
    }

    @GetMapping
    public PageResponse<ReportView> listMine(
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        var pageable = ContributionPage.parse(page, size, sort, "createdAt");
        return reports.getMyReports(principal, status, pageable);
    }

    @GetMapping("/{reportId}")
    public ReportView get(
            @AuthenticationPrincipal AuthPrincipal principal,
            @PathVariable UUID reportId) {
        return reports.getReport(principal, reportId);
    }
}
