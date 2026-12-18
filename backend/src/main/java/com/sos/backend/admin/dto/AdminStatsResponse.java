package com.sos.backend.admin.dto;

import java.util.Map;

/** Real aggregate counts for the Admin dashboard. */
public record AdminStatsResponse(
        Map<String, Long> resourcesByStatus,
        long pendingProposals,
        long openReports,
        long emergencyContactsToVerify) {
    public AdminStatsResponse {
        resourcesByStatus = Map.copyOf(resourcesByStatus);
    }
}
