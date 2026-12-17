package com.sos.backend.proposal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "resource_proposals", schema = "sos")
public class ResourceProposal {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "submitted_by_user_id", nullable = false)
    private UUID submittedByUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation", nullable = false, length = 12)
    private ProposalOperation operation;

    @Column(name = "target_resource_id")
    private UUID targetResourceId;

    @Column(name = "base_resource_version")
    private Integer baseResourceVersion;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "proposed_data", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> proposedData;

    @Column(name = "schema_version", nullable = false, columnDefinition = "smallint")
    private Short schemaVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "moderation_status", nullable = false, length = 16)
    private ProposalStatus moderationStatus = ProposalStatus.SUBMITTED;

    @Column(name = "reviewed_by_user_id")
    private UUID reviewedByUserId;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "review_note", columnDefinition = "text")
    private String reviewNote;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ResourceProposal() { }

    public ResourceProposal(UUID submittedByUserId, ProposalOperation operation,
            UUID targetResourceId, Integer baseResourceVersion, Map<String, Object> proposedData,
            Short schemaVersion) {
        this.submittedByUserId = Objects.requireNonNull(submittedByUserId, "submittedByUserId");
        this.operation = Objects.requireNonNull(operation, "operation");
        this.proposedData = new LinkedHashMap<>(Objects.requireNonNull(proposedData, "proposedData"));
        this.schemaVersion = schemaVersion == null ? (short) 1 : schemaVersion;

        if (this.schemaVersion <= 0) {
            throw new IllegalArgumentException("schemaVersion must be greater than zero.");
        }
        if (operation == ProposalOperation.CREATE && (targetResourceId != null || baseResourceVersion != null)) {
            throw new IllegalArgumentException("CREATE proposals cannot have a resource target or base version.");
        }
        if (operation == ProposalOperation.UPDATE
                && (targetResourceId == null || baseResourceVersion == null || baseResourceVersion <= 0)) {
            throw new IllegalArgumentException("UPDATE proposals require a target and a positive base version.");
        }

        this.targetResourceId = targetResourceId;
        this.baseResourceVersion = baseResourceVersion;
        this.submittedAt = Instant.now();
        this.updatedAt = this.submittedAt;
    }

    public UUID getId() { return id; }
    public UUID getSubmittedByUserId() { return submittedByUserId; }
    public ProposalOperation getOperation() { return operation; }
    public UUID getTargetResourceId() { return targetResourceId; }
    public Integer getBaseResourceVersion() { return baseResourceVersion; }
    public Map<String, Object> getProposedData() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(proposedData));
    }
    public Short getSchemaVersion() { return schemaVersion; }
    public ProposalStatus getModerationStatus() { return moderationStatus; }
    public UUID getReviewedByUserId() { return reviewedByUserId; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getReviewedAt() { return reviewedAt; }
    public String getReviewNote() { return reviewNote; }
    public Instant getUpdatedAt() { return updatedAt; }

    /** Applies one already-authorized workflow transition to this proposal. */
    public void transitionTo(ProposalStatus newStatus, UUID reviewerId, Instant changedAt, String reason) {
        Objects.requireNonNull(newStatus, "newStatus");
        Objects.requireNonNull(changedAt, "changedAt");
        boolean allowed = switch (moderationStatus) {
            case SUBMITTED -> newStatus == ProposalStatus.IN_REVIEW || newStatus == ProposalStatus.WITHDRAWN;
            case IN_REVIEW -> newStatus == ProposalStatus.ACCEPTED
                    || newStatus == ProposalStatus.REJECTED || newStatus == ProposalStatus.WITHDRAWN;
            case ACCEPTED, REJECTED, WITHDRAWN -> false;
        };
        if (!allowed) {
            throw new IllegalStateException("Invalid proposal status transition.");
        }
        if ((newStatus == ProposalStatus.ACCEPTED || newStatus == ProposalStatus.REJECTED)
                && reviewerId == null) {
            throw new IllegalArgumentException("A reviewer is required for a final moderation decision.");
        }

        moderationStatus = newStatus;
        updatedAt = changedAt;
        reviewNote = reason;
        if (newStatus == ProposalStatus.ACCEPTED || newStatus == ProposalStatus.REJECTED) {
            reviewedByUserId = reviewerId;
            reviewedAt = changedAt;
        }
    }
}
