package com.sos.backend.admin.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sos.backend.admin.repository.AdminStatsReadRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AdminStatsServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-17T12:00:00Z");

    private final AdminStatsReadRepository repository = mock(AdminStatsReadRepository.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final AdminStatsService service = new AdminStatsService(repository, clock);

    @Test
    void returnsRepositoryAggregatesAndUsesOneControlledInstant() {
        when(repository.resourcesByPublicationStatus()).thenReturn(Map.of("PUBLISHED", 4L));
        when(repository.pendingProposals()).thenReturn(3L);
        when(repository.openReports()).thenReturn(2L);
        when(repository.emergencyContactsToVerify(NOW)).thenReturn(1L);

        var result = service.getStats();

        assertEquals(Map.of("PUBLISHED", 4L), result.resourcesByStatus());
        assertEquals(3L, result.pendingProposals());
        assertEquals(2L, result.openReports());
        assertEquals(1L, result.emergencyContactsToVerify());
        verify(repository).emergencyContactsToVerify(NOW);
    }

    @Test
    void propagatesRepositoryFailuresInsteadOfReturningFakeZeroes() {
        when(repository.resourcesByPublicationStatus()).thenThrow(new IllegalStateException("database unavailable"));

        assertThrows(IllegalStateException.class, service::getStats);
    }
}
