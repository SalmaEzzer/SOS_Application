package com.sos.backend.report.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "report_status_history", schema = "sos")
public class ReportStatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "report_id", nullable = false)
    private UUID reportId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 16)
    private ReportStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 16)
    private ReportStatus toStatus;

    @Column(name = "changed_by_user_id")
    private UUID changedByUserId;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    @Column(name = "reason", columnDefinition = "text")
    private String reason;

    protected ReportStatusHistory() { }

    public ReportStatusHistory(UUID reportId, ReportStatus fromStatus, ReportStatus toStatus,
            UUID changedByUserId, Instant changedAt, String reason) {
        this.reportId = Objects.requireNonNull(reportId, "reportId");
        this.fromStatus = fromStatus;
        this.toStatus = Objects.requireNonNull(toStatus, "toStatus");
        this.changedByUserId = changedByUserId;
        this.changedAt = Objects.requireNonNull(changedAt, "changedAt");
        this.reason = reason;
    }

    public UUID getId() { return id; }
    public UUID getReportId() { return reportId; }
    public ReportStatus getFromStatus() { return fromStatus; }
    public ReportStatus getToStatus() { return toStatus; }
    public UUID getChangedByUserId() { return changedByUserId; }
    public Instant getChangedAt() { return changedAt; }
    public String getReason() { return reason; }
}
