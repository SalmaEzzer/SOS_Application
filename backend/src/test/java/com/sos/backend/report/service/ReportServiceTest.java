package com.sos.backend.report.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sos.backend.exception.ApiException;
import com.sos.backend.report.dto.ReportCreateRequest;
import com.sos.backend.report.dto.ReportReviewRequest;
import com.sos.backend.report.dto.ReportTarget;
import com.sos.backend.report.dto.ReportTargetType;
import com.sos.backend.report.entity.Report;
import com.sos.backend.report.entity.ReportStatus;
import com.sos.backend.report.entity.ReportStatusHistory;
import com.sos.backend.report.entity.ReportType;
import com.sos.backend.report.mapper.ReportMapper;
import com.sos.backend.report.repository.ReportRepository;
import com.sos.backend.report.repository.ReportStatusHistoryRepository;
import com.sos.backend.security.AuthPrincipal;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID OTHER_USER_ID = UUID.randomUUID();
    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final UUID RESOURCE_ID = UUID.randomUUID();
    private static final UUID CONTACT_ID = UUID.randomUUID();
    private static final UUID REPORT_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-17T12:00:00Z");

    @Mock ReportRepository reports;
    @Mock ReportStatusHistoryRepository history;
    @Mock JdbcTemplate jdbc;

    private ReportService service;

    @BeforeEach
    void setUp() {
        service = new ReportService(reports, history, new ReportMapper(), jdbc,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createForResourceTakesAuthorFromPrincipalAndWritesInitialHistory() throws Exception {
        stubTargetExists(true);
        stubReportSaveWithId();

        var receipt = service.createReport(user(), new ReportCreateRequest(
                new ReportTarget(ReportTargetType.RESOURCE, RESOURCE_ID),
                ReportType.INCORRECT_INFORMATION, "Adresse inexacte"));

        assertEquals(REPORT_ID, receipt.id());
        assertEquals(ReportStatus.OPEN, receipt.status());
        assertEquals(NOW, receipt.createdAt());
        ArgumentCaptor<Report> reportCaptor = ArgumentCaptor.forClass(Report.class);
        verify(reports).save(reportCaptor.capture());
        assertEquals(USER_ID, reportCaptor.getValue().getReportedByUserId());
        assertEquals(RESOURCE_ID, reportCaptor.getValue().getResourceId());
        assertNull(reportCaptor.getValue().getEmergencyContactId());

        ArgumentCaptor<ReportStatusHistory> eventCaptor = ArgumentCaptor.forClass(ReportStatusHistory.class);
        verify(history).save(eventCaptor.capture());
        assertEquals(REPORT_ID, eventCaptor.getValue().getReportId());
        assertNull(eventCaptor.getValue().getFromStatus());
        assertEquals(ReportStatus.OPEN, eventCaptor.getValue().getToStatus());
        assertEquals(USER_ID, eventCaptor.getValue().getChangedByUserId());
        assertEquals(NOW, eventCaptor.getValue().getChangedAt());
    }

    @Test
    void createForEmergencyContactChecksThatTargetAndStoresIt() throws Exception {
        stubTargetExists(true);
        stubReportSaveWithId();

        service.createReport(user(), new ReportCreateRequest(
                new ReportTarget(ReportTargetType.EMERGENCY_CONTACT, CONTACT_ID),
                ReportType.CLOSED, null));

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbc).queryForObject(sql.capture(), eq(Boolean.class), eq(CONTACT_ID));
        assertTrue(sql.getValue().contains("sos.emergency_contacts"));
        ArgumentCaptor<Report> reportCaptor = ArgumentCaptor.forClass(Report.class);
        verify(reports).save(reportCaptor.capture());
        assertNull(reportCaptor.getValue().getResourceId());
        assertEquals(CONTACT_ID, reportCaptor.getValue().getEmergencyContactId());
    }

    @Test
    void missingTargetReturnsNotFoundWithoutSaving() {
        stubTargetExists(false);

        ApiException error = assertThrows(ApiException.class, () -> service.createReport(user(),
                new ReportCreateRequest(new ReportTarget(ReportTargetType.RESOURCE, RESOURCE_ID),
                        ReportType.OTHER, null)));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        verify(reports, never()).save(any());
        verify(history, never()).save(any());
    }

    @Test
    void descriptionOver4000CharactersIsRejected() {
        String description = "x".repeat(4001);
        ApiException error = assertThrows(ApiException.class, () -> service.createReport(user(),
                new ReportCreateRequest(new ReportTarget(ReportTargetType.RESOURCE, RESOURCE_ID),
                        ReportType.OTHER, description)));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verify(jdbc, never()).queryForObject(anyString(), eq(Boolean.class), any());
    }

    @Test
    void userListIsScopedToPrincipalAndStatus() {
        Pageable requested = PageRequest.of(1, 10, Sort.by("createdAt"));
        when(reports.findAllByReportedByUserIdAndStatus(USER_ID, ReportStatus.IN_REVIEW, requested))
                .thenReturn(new PageImpl<>(List.of(), requested, 0));

        service.getMyReports(user(), ReportStatus.IN_REVIEW, requested);

        verify(reports).findAllByReportedByUserIdAndStatus(USER_ID, ReportStatus.IN_REVIEW, requested);
    }

    @Test
    void anotherUserGetsNotFoundButAdminCanReadReport() throws Exception {
        Report report = report(USER_ID, ReportStatus.OPEN);
        setId(report, REPORT_ID);
        when(reports.findById(REPORT_ID)).thenReturn(java.util.Optional.of(report));

        ApiException error = assertThrows(ApiException.class, () -> service.getReport(otherUser(), REPORT_ID));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatus());
        assertEquals(REPORT_ID, service.getReport(admin(), REPORT_ID).id());
    }

    @Test
    void adminQueueAppliesFiltersAndCapsPageSize() {
        Pageable requested = PageRequest.of(0, 100, Sort.by("reportType"));
        when(reports.findForAdminQueue(eq(ReportStatus.OPEN), eq(ReportType.CLOSED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.getAdminReports(admin(), ReportStatus.OPEN, ReportType.CLOSED, requested);

        ArgumentCaptor<Pageable> pageCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(reports).findForAdminQueue(eq(ReportStatus.OPEN), eq(ReportType.CLOSED), pageCaptor.capture());
        assertEquals(50, pageCaptor.getValue().getPageSize());
        assertEquals("createdAt", pageCaptor.getValue().getSort().getOrderFor("createdAt").getProperty());
    }

    @Test
    void userCannotReadAdminQueueOrProcessReports() {
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> service.getAdminReports(user(), null, null, Pageable.unpaged())).getStatus());
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> service.reviewReport(user(), REPORT_ID,
                        new ReportReviewRequest(ReportStatus.IN_REVIEW, null))).getStatus());
        verify(reports, never()).findByIdForUpdate(any());
    }

    @Test
    void adminTransitionsCreateChronologicalHistoryAndTerminalFields() throws Exception {
        Report report = report(USER_ID, ReportStatus.OPEN);
        setId(report, REPORT_ID);
        when(reports.findByIdForUpdate(REPORT_ID)).thenReturn(java.util.Optional.of(report));

        assertEquals(ReportStatus.IN_REVIEW, service.reviewReport(admin(), REPORT_ID,
                new ReportReviewRequest(ReportStatus.IN_REVIEW, null)).status());
        assertEquals(ReportStatus.RESOLVED, service.reviewReport(admin(), REPORT_ID,
                new ReportReviewRequest(ReportStatus.RESOLVED, "Coordonnées corrigées")).status());

        ArgumentCaptor<ReportStatusHistory> eventCaptor = ArgumentCaptor.forClass(ReportStatusHistory.class);
        org.mockito.Mockito.verify(history, org.mockito.Mockito.times(2)).save(eventCaptor.capture());
        List<ReportStatusHistory> events = eventCaptor.getAllValues();
        assertEquals(ReportStatus.OPEN, events.get(0).getFromStatus());
        assertEquals(ReportStatus.IN_REVIEW, events.get(0).getToStatus());
        assertNull(events.get(0).getReason());
        assertEquals(ReportStatus.IN_REVIEW, events.get(1).getFromStatus());
        assertEquals(ReportStatus.RESOLVED, events.get(1).getToStatus());
        assertEquals("Coordonnées corrigées", events.get(1).getReason());
        assertEquals(NOW, report.getResolvedAt());
        assertEquals("Coordonnées corrigées", report.getResolutionNote());
    }

    @Test
    void dismissedIsAllowedFromInReviewAndRequiresNote() throws Exception {
        Report report = report(USER_ID, ReportStatus.IN_REVIEW);
        setId(report, REPORT_ID);
        when(reports.findByIdForUpdate(REPORT_ID)).thenReturn(java.util.Optional.of(report));

        var view = service.reviewReport(admin(), REPORT_ID,
                new ReportReviewRequest(ReportStatus.DISMISSED, "Signalement non confirmé"));

        assertEquals(ReportStatus.DISMISSED, view.status());
        assertEquals(NOW, report.getResolvedAt());
        verify(history).save(any(ReportStatusHistory.class));
    }

    @Test
    void invalidTransitionAndInvalidNotesAreRejected() throws Exception {
        Report report = report(USER_ID, ReportStatus.OPEN);
        setId(report, REPORT_ID);
        when(reports.findByIdForUpdate(REPORT_ID)).thenReturn(java.util.Optional.of(report));

        assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> service.reviewReport(admin(),
                REPORT_ID, new ReportReviewRequest(ReportStatus.RESOLVED, "Résolu"))).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> service.reviewReport(admin(),
                REPORT_ID, new ReportReviewRequest(ReportStatus.IN_REVIEW, "note interdite"))).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> service.reviewReport(admin(),
                REPORT_ID, new ReportReviewRequest(ReportStatus.RESOLVED, " "))).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> service.reviewReport(admin(),
                REPORT_ID, new ReportReviewRequest(ReportStatus.RESOLVED, "x".repeat(2001)))).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> service.reviewReport(admin(),
                REPORT_ID, new ReportReviewRequest(ReportStatus.OPEN, null))).getStatus());
        verify(history, never()).save(any());
    }

    @Test
    void historyFailureIsPropagatedAndReviewMethodIsTransactional() throws Exception {
        Report report = report(USER_ID, ReportStatus.OPEN);
        setId(report, REPORT_ID);
        when(reports.findByIdForUpdate(REPORT_ID)).thenReturn(java.util.Optional.of(report));
        when(history.save(any(ReportStatusHistory.class)))
                .thenThrow(new DataAccessResourceFailureException("history insert failed"));

        assertThrows(DataAccessResourceFailureException.class, () -> service.reviewReport(admin(), REPORT_ID,
                new ReportReviewRequest(ReportStatus.IN_REVIEW, null)));
        var transaction = ReportService.class.getMethod("reviewReport", AuthPrincipal.class,
                UUID.class, ReportReviewRequest.class).getAnnotation(Transactional.class);
        assertNotNull(transaction);
        org.junit.jupiter.api.Assertions.assertFalse(transaction.readOnly());
    }

    @Test
    void unpagedRequestUsesDefaultAndSortFieldsAreWhitelisted() {
        when(reports.findAllByReportedByUserId(eq(USER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        service.getMyReports(user(), null, Pageable.unpaged());

        ArgumentCaptor<Pageable> pageCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(reports).findAllByReportedByUserId(eq(USER_ID), pageCaptor.capture());
        assertEquals(20, pageCaptor.getValue().getPageSize());
        assertEquals("createdAt", pageCaptor.getValue().getSort().getOrderFor("createdAt").getProperty());
    }

    private void stubTargetExists(boolean exists) {
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), any())).thenReturn(exists);
    }

    private void stubReportSaveWithId() throws Exception {
        when(reports.save(any(Report.class))).thenAnswer(invocation -> {
            Report report = invocation.getArgument(0);
            setId(report, REPORT_ID);
            return report;
        });
    }

    private static Report report(UUID owner, ReportStatus status) {
        Report report = new Report(owner, RESOURCE_ID, null, ReportType.OTHER, null, NOW.minusSeconds(60));
        if (status == ReportStatus.IN_REVIEW) report.transitionTo(ReportStatus.IN_REVIEW, null, NOW.minusSeconds(30));
        if (status == ReportStatus.RESOLVED || status == ReportStatus.DISMISSED) {
            report.transitionTo(ReportStatus.IN_REVIEW, null, NOW.minusSeconds(30));
            report.transitionTo(status, "Already decided", NOW.minusSeconds(15));
        }
        return report;
    }

    private static void setId(Report report, UUID id) throws Exception {
        Field field = Report.class.getDeclaredField("id");
        field.setAccessible(true);
        field.set(report, id);
    }

    private static AuthPrincipal user() { return principal(USER_ID, "USER"); }
    private static AuthPrincipal otherUser() { return principal(OTHER_USER_ID, "USER"); }
    private static AuthPrincipal admin() { return principal(ADMIN_ID, "ADMIN"); }

    private static AuthPrincipal principal(UUID id, String role) {
        return new AuthPrincipal(id, role.toLowerCase() + "@example.test", Set.of(role));
    }

}
