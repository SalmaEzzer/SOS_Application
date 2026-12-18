package com.sos.backend.report.repository;

import com.sos.backend.report.entity.ReportStatusHistory;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportStatusHistoryRepository extends JpaRepository<ReportStatusHistory, UUID> {
    List<ReportStatusHistory> findAllByReportIdOrderByChangedAtAscIdAsc(UUID reportId);
}
