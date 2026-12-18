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
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "resource_proposal_status_history", schema = "sos")
public class ResourceProposalStatusHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "proposal_id", nullable = false)
    private UUID proposalId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 16)
    private ProposalStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 16)
    private ProposalStatus toStatus;

    @Column(name = "changed_by_user_id")
    private UUID changedByUserId;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    @Column(name = "reason", columnDefinition = "text")
    private String reason;

    protected ResourceProposalStatusHistory() { }

    public ResourceProposalStatusHistory(UUID proposalId, ProposalStatus fromStatus,
            ProposalStatus toStatus, UUID changedByUserId, Instant changedAt, String reason) {
        this.proposalId = Objects.requireNonNull(proposalId, "proposalId");
        this.fromStatus = fromStatus;
        this.toStatus = Objects.requireNonNull(toStatus, "toStatus");
        this.changedByUserId = changedByUserId;
        this.changedAt = changedAt == null ? Instant.now() : changedAt;
        this.reason = reason;
    }

    public UUID getId() { return id; }
    public UUID getProposalId() { return proposalId; }
    public ProposalStatus getFromStatus() { return fromStatus; }
    public ProposalStatus getToStatus() { return toStatus; }
    public UUID getChangedByUserId() { return changedByUserId; }
    public Instant getChangedAt() { return changedAt; }
    public String getReason() { return reason; }
}
