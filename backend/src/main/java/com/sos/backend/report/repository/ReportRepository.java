package com.sos.backend.report.repository;

import com.sos.backend.report.entity.Report;
import com.sos.backend.report.entity.ReportStatus;
import com.sos.backend.report.entity.ReportType;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportRepository extends JpaRepository<Report, UUID> {
    Page<Report> findAllByReportedByUserId(UUID reportedByUserId, Pageable pageable);

    Page<Report> findAllByReportedByUserIdAndStatus(
            UUID reportedByUserId, ReportStatus status, Pageable pageable);

    @Query("select report from Report report "
            + "where (:status is null or report.status = :status) "
            + "and (:reportType is null or report.reportType = :reportType)")
    Page<Report> findForAdminQueue(@Param("status") ReportStatus status,
            @Param("reportType") ReportType reportType, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select report from Report report where report.id = :id")
    Optional<Report> findByIdForUpdate(@Param("id") UUID id);
}
