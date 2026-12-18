package com.sos.backend.admin.service;

import com.sos.backend.admin.dto.AdminStatsResponse;
import com.sos.backend.admin.repository.AdminStatsReadRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminStatsService {
    private final AdminStatsReadRepository stats;
    private final Clock clock;

    public AdminStatsService(AdminStatsReadRepository stats, Clock clock) {
        this.stats = stats;
        this.clock = clock;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AdminStatsResponse getStats() {
        var asOf = clock.instant();
        return new AdminStatsResponse(
                stats.resourcesByPublicationStatus(),
                stats.pendingProposals(),
                stats.openReports(),
                stats.emergencyContactsToVerify(asOf));
    }
}
