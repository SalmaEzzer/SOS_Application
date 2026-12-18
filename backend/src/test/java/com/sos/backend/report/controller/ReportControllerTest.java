package com.sos.backend.report.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.report.dto.ReportCreateRequest;
import com.sos.backend.report.dto.ReportReceipt;
import com.sos.backend.report.dto.ReportReviewRequest;
import com.sos.backend.report.dto.ReportView;
import com.sos.backend.report.entity.ReportStatus;
import com.sos.backend.report.entity.ReportType;
import com.sos.backend.report.service.ReportService;
import com.sos.backend.security.AuthPrincipal;
import com.sos.backend.security.SecurityConfig;
import com.sos.backend.security.SessionAuthenticationFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(controllers = {ReportController.class, AdminReportController.class})
@Import(SecurityConfig.class)
class ReportControllerTest {
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final UUID REPORT_ID = UUID.randomUUID();
    private static final UUID RESOURCE_ID = UUID.randomUUID();

    @Autowired MockMvc mvc;
    @MockitoBean ReportService reports;
    @MockitoBean SessionAuthenticationFilter authenticationFilter;

    @BeforeEach
    void passThroughSessionFilter() throws Exception {
        doAnswer(invocation -> {
            ServletRequest request = invocation.getArgument(0);
            ServletResponse response = invocation.getArgument(1);
            FilterChain chain = invocation.getArgument(2);
            chain.doFilter(request, response);
            return null;
        }).when(authenticationFilter).doFilter(any(ServletRequest.class), any(ServletResponse.class),
                any(FilterChain.class));
    }

    @Test
    void userCanCreateReportAndServerPrincipalIsPassedToService() throws Exception {
        when(reports.createReport(any(), any(ReportCreateRequest.class)))
                .thenReturn(new ReportReceipt(REPORT_ID, ReportStatus.OPEN,
                        Instant.parse("2026-12-17T12:00:00Z")));

        mvc.perform(post("/api/v1/reports").with(asUser()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"target":{"targetType":"RESOURCE","id":"%s"},"reportType":"OTHER","description":"Test","reportedByUserId":"%s"}
                                """.formatted(RESOURCE_ID, UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/reports/" + REPORT_ID))
                .andExpect(jsonPath("$.id").value(REPORT_ID.toString()))
                .andExpect(jsonPath("$.status").value("OPEN"));

        verify(reports).createReport(eq(principal(USER_ID, "USER")), any(ReportCreateRequest.class));
    }

    @Test
    void invalidTargetAndLongDescriptionAreRejectedBeforeService() throws Exception {
        mvc.perform(post("/api/v1/reports").with(asUser()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"target\":{\"targetType\":\"RESOURCE\",\"id\":null},\"reportType\":\"OTHER\"}"))
                .andExpect(status().isBadRequest());

        String longDescription = "x".repeat(4001);
        mvc.perform(post("/api/v1/reports").with(asUser()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"target\":{\"targetType\":\"RESOURCE\",\"id\":\"" + RESOURCE_ID
                                + "\"},\"reportType\":\"OTHER\",\"description\":\"" + longDescription + "\"}"))
                .andExpect(status().isBadRequest());
        verify(reports, never()).createReport(any(), any());
    }

    @Test
    void rejectsInvalidSortAndPaginationForBothQueues() throws Exception {
        for (String route : new String[]{"/api/v1/reports", "/api/v1/admin/reports"}) {
            var actor = route.contains("/admin/") ? asAdmin() : asUser();
            mvc.perform(get(route).with(actor).param("sort", "id,asc")).andExpect(status().isBadRequest());
            mvc.perform(get(route).with(actor).param("sort", "updatedAt,wrong")).andExpect(status().isBadRequest());
            mvc.perform(get(route).with(actor).param("size", "51")).andExpect(status().isBadRequest());
            mvc.perform(get(route).with(actor).param("page", "-1")).andExpect(status().isBadRequest());
        }
    }

    @Test
    void userListBindsStatusAndPagination() throws Exception {
        when(reports.getMyReports(any(), eq(ReportStatus.IN_REVIEW), any(Pageable.class)))
                .thenReturn(emptyPage());

        mvc.perform(get("/api/v1/reports").with(asUser()).param("status", "IN_REVIEW")
                        .param("page", "2").param("size", "30").param("sort", "createdAt,asc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").isArray());

        var captor = org.mockito.ArgumentCaptor.forClass(Pageable.class);
        verify(reports).getMyReports(eq(principal(USER_ID, "USER")), eq(ReportStatus.IN_REVIEW), captor.capture());
        org.junit.jupiter.api.Assertions.assertEquals(2, captor.getValue().getPageNumber());
        org.junit.jupiter.api.Assertions.assertEquals(30, captor.getValue().getPageSize());
    }

    @Test
    void userCanReadOwnReportDto() throws Exception {
        when(reports.getReport(any(), eq(REPORT_ID))).thenReturn(view(ReportStatus.OPEN));
        mvc.perform(get("/api/v1/reports/{reportId}", REPORT_ID).with(asUser()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(REPORT_ID.toString()))
                .andExpect(jsonPath("$.resourceId").value(RESOURCE_ID.toString()))
                .andExpect(jsonPath("$.status").value("OPEN"));
        verify(reports).getReport(eq(principal(USER_ID, "USER")), eq(REPORT_ID));
    }

    @Test
    void userCannotAccessAdminReportRoutes() throws Exception {
        mvc.perform(get("/api/v1/admin/reports").with(asUser())).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/admin/reports/{reportId}/review", REPORT_ID).with(asUser())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"resolutionNote\":\"Fait\"}"))
                .andExpect(status().isForbidden());
        verify(reports, never()).getAdminReports(any(), any(), any(), any());
        verify(reports, never()).reviewReport(any(), any(), any());
    }

    @Test
    void adminCanFilterQueueAndReviewReport() throws Exception {
        when(reports.getAdminReports(any(), eq(ReportStatus.OPEN), eq(ReportType.CLOSED), any(Pageable.class)))
                .thenReturn(emptyPage());
        when(reports.reviewReport(any(), eq(REPORT_ID), any(ReportReviewRequest.class)))
                .thenReturn(view(ReportStatus.RESOLVED));

        mvc.perform(get("/api/v1/admin/reports").with(asAdmin())
                        .param("status", "OPEN").param("reportType", "CLOSED"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/admin/reports/{reportId}/review", REPORT_ID).with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"resolutionNote\":\"Information confirmée\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESOLVED"));

        verify(reports).getAdminReports(eq(principal(ADMIN_ID, "ADMIN")), eq(ReportStatus.OPEN),
                eq(ReportType.CLOSED), any(Pageable.class));
    }

    @Test
    void reviewValidationRejectsResolutionNoteForInReview() throws Exception {
        mvc.perform(post("/api/v1/admin/reports/{reportId}/review", REPORT_ID).with(asAdmin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_REVIEW\",\"resolutionNote\":\"interdit\"}"))
                .andExpect(status().isBadRequest());
        verify(reports, never()).reviewReport(any(), any(), any());
    }

    @Test
    void unauthenticatedUserCannotCallReportRoutes() throws Exception {
        mvc.perform(get("/api/v1/reports")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/reports")).andExpect(status().isUnauthorized());
    }

    private static PageResponse<ReportView> emptyPage() {
        return new PageResponse<>(List.of(), new PageMetadata(0, 20, 0, 0, false));
    }

    private static ReportView view(ReportStatus status) {
        return new ReportView(REPORT_ID, status, Instant.parse("2026-12-17T12:00:00Z"),
                RESOURCE_ID, null, ReportType.OTHER, "Test", status == ReportStatus.RESOLVED ? "Fait" : null);
    }

    private static RequestPostProcessor asUser() { return authentication(auth("USER")); }
    private static RequestPostProcessor asAdmin() { return authentication(auth("ADMIN")); }

    private static UsernamePasswordAuthenticationToken auth(String role) {
        UUID userId = "ADMIN".equals(role) ? ADMIN_ID : USER_ID;
        return UsernamePasswordAuthenticationToken.authenticated(principal(userId, role), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    private static AuthPrincipal principal(UUID userId, String role) {
        return new AuthPrincipal(userId, role.toLowerCase() + "@example.test", Set.of(role));
    }
}
