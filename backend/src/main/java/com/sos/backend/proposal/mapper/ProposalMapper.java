package com.sos.backend.proposal.mapper;

import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.proposal.dto.ProposalResponse;
import com.sos.backend.proposal.dto.ProposalStatusHistoryResponse;
import com.sos.backend.proposal.entity.ResourceProposal;
import com.sos.backend.proposal.entity.ResourceProposalStatusHistory;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

@Component
public class ProposalMapper {
    public ProposalResponse toResponse(ResourceProposal proposal) {
        return new ProposalResponse(proposal.getId(), proposal.getOperation(), proposal.getTargetResourceId(),
                proposal.getBaseResourceVersion(), proposal.getProposedData(), proposal.getSchemaVersion(),
                proposal.getModerationStatus(), proposal.getSubmittedAt(), proposal.getReviewedAt(),
                proposal.getReviewNote());
    }

    public PageResponse<ProposalResponse> toPageResponse(Page<ResourceProposal> proposals) {
        List<ProposalResponse> content = proposals.getContent().stream().map(this::toResponse).toList();
        return new PageResponse<>(content, new PageMetadata(proposals.getNumber(), proposals.getSize(),
                proposals.getTotalElements(), proposals.getTotalPages(), proposals.hasNext()));
    }

    public ProposalStatusHistoryResponse toHistoryResponse(ResourceProposalStatusHistory event) {
        return new ProposalStatusHistoryResponse(event.getFromStatus(), event.getToStatus(),
                event.getChangedAt(), event.getReason());
    }
}
