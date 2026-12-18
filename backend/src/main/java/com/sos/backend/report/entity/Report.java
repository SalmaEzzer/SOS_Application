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
@Table(name = "reports", schema = "sos")
public class Report {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "reported_by_user_id", nullable = false)
    private UUID reportedByUserId;

    @Column(name = "resource_id")
    private UUID resourceId;

    @Column(name = "emergency_contact_id")
    private UUID emergencyContactId;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_type", nullable = false, length = 32)
    private ReportType reportType;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private ReportStatus status = ReportStatus.OPEN;

    @Column(name = "assigned_to_user_id")
    private UUID assignedToUserId;

    @Column(name = "resolution_note", columnDefinition = "text")
    private String resolutionNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected Report() { }

    public Report(UUID reportedByUserId, UUID resourceId, UUID emergencyContactId,
            ReportType reportType, String description, Instant createdAt) {
        this.reportedByUserId = Objects.requireNonNull(reportedByUserId, "reportedByUserId");
        if ((resourceId == null) == (emergencyContactId == null)) {
            throw new IllegalArgumentException("Exactly one report target is required.");
        }
        this.resourceId = resourceId;
        this.emergencyContactId = emergencyContactId;
        this.reportType = Objects.requireNonNull(reportType, "reportType");
        validateDescription(description);
        this.description = description;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = createdAt;
        this.status = ReportStatus.OPEN;
    }

    public UUID getId() { return id; }
    public UUID getReportedByUserId() { return reportedByUserId; }
    public UUID getResourceId() { return resourceId; }
    public UUID getEmergencyContactId() { return emergencyContactId; }
    public ReportType getReportType() { return reportType; }
    public String getDescription() { return description; }
    public ReportStatus getStatus() { return status; }
    public UUID getAssignedToUserId() { return assignedToUserId; }
    public String getResolutionNote() { return resolutionNote; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getResolvedAt() { return resolvedAt; }

    /** Applies one status transition after the service has checked the caller's permissions. */
    public void transitionTo(ReportStatus newStatus, String note, Instant changedAt) {
        Objects.requireNonNull(newStatus, "newStatus");
        Objects.requireNonNull(changedAt, "changedAt");
        if (!((status == ReportStatus.OPEN && newStatus == ReportStatus.IN_REVIEW)
                || (status == ReportStatus.IN_REVIEW
                        && (newStatus == ReportStatus.RESOLVED || newStatus == ReportStatus.DISMISSED)))) {
            throw new IllegalStateException("Invalid report status transition.");
        }
        validateResolutionNote(newStatus, note);
        status = newStatus;
        resolutionNote = note;
        updatedAt = changedAt;
        resolvedAt = newStatus == ReportStatus.RESOLVED || newStatus == ReportStatus.DISMISSED
                ? changedAt : null;
    }

    private static void validateDescription(String description) {
        if (description != null && description.length() > 4000) {
            throw new IllegalArgumentException("Description cannot exceed 4000 characters.");
        }
    }

    private static void validateResolutionNote(ReportStatus status, String note) {
        if (status == ReportStatus.IN_REVIEW && note != null) {
            throw new IllegalArgumentException("A resolution note is not allowed for IN_REVIEW.");
        }
        if (status == ReportStatus.RESOLVED || status == ReportStatus.DISMISSED) {
            if (note == null || note.isBlank()) {
                throw new IllegalArgumentException("A resolution note is required for a terminal status.");
            }
            if (note.length() > 2000) {
                throw new IllegalArgumentException("Resolution note cannot exceed 2000 characters.");
            }
        }
    }
}
