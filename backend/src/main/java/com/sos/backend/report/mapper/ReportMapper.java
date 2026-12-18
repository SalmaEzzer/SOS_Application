package com.sos.backend.report.mapper;

import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.report.dto.ReportReceipt;
import com.sos.backend.report.dto.ReportView;
import com.sos.backend.report.entity.Report;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

@Component
public class ReportMapper {
    public ReportReceipt toReceipt(Report report) {
        return new ReportReceipt(report.getId(), report.getStatus(), report.getCreatedAt());
    }

    public ReportView toView(Report report) {
        return new ReportView(report.getId(), report.getStatus(), report.getCreatedAt(),
                report.getResourceId(), report.getEmergencyContactId(), report.getReportType(),
                report.getDescription(), report.getResolutionNote());
    }

    public PageResponse<ReportView> toPageResponse(Page<Report> reports) {
        List<ReportView> content = reports.getContent().stream().map(this::toView).toList();
        return new PageResponse<>(content, new PageMetadata(reports.getNumber(), reports.getSize(),
                reports.getTotalElements(), reports.getTotalPages(), reports.hasNext()));
    }
}
