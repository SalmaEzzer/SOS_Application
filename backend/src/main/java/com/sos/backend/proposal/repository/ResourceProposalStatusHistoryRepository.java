package com.sos.backend.proposal.repository;

import com.sos.backend.proposal.entity.ResourceProposalStatusHistory;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResourceProposalStatusHistoryRepository
        extends JpaRepository<ResourceProposalStatusHistory, UUID> {
    List<ResourceProposalStatusHistory> findAllByProposalIdOrderByChangedAtAscIdAsc(UUID proposalId);
}
