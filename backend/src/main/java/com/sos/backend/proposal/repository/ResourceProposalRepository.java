package com.sos.backend.proposal.repository;

import com.sos.backend.proposal.entity.ProposalStatus;
import com.sos.backend.proposal.entity.ResourceProposal;
import java.util.UUID;
import java.util.Collection;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResourceProposalRepository extends JpaRepository<ResourceProposal, UUID> {
    Page<ResourceProposal> findAllBySubmittedByUserId(UUID submittedByUserId, Pageable pageable);

    Page<ResourceProposal> findAllBySubmittedByUserIdAndModerationStatus(
            UUID submittedByUserId, ProposalStatus moderationStatus, Pageable pageable);

    Page<ResourceProposal> findAllByModerationStatus(ProposalStatus moderationStatus, Pageable pageable);

    Page<ResourceProposal> findAllByModerationStatusIn(Collection<ProposalStatus> statuses, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select proposal from ResourceProposal proposal where proposal.id = :id")
    Optional<ResourceProposal> findByIdForUpdate(@Param("id") UUID id);

    @Query("select proposal from ResourceProposal proposal")
    Page<ResourceProposal> findModerationQueue(Pageable pageable);
}
