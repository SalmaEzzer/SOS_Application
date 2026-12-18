package com.sos.backend.proposal.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sos.backend.common.PageMetadata;
import com.sos.backend.common.PageResponse;
import com.sos.backend.proposal.dto.ProposalCreateRequest;
import com.sos.backend.proposal.dto.ProposalDecision;
import com.sos.backend.proposal.dto.ProposalResponse;
import com.sos.backend.proposal.dto.ProposalReviewRequest;
import com.sos.backend.proposal.entity.ProposalOperation;
import com.sos.backend.proposal.entity.ProposalStatus;
import com.sos.backend.proposal.service.ProposalService;
import com.sos.backend.security.AuthPrincipal;
import com.sos.backend.security.SecurityConfig;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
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
import com.sos.backend.security.SessionAuthenticationFilter;

@WebMvcTest(controllers = {ProposalController.class, AdminProposalController.class})
@Import(SecurityConfig.class)
class ProposalControllerTest {
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final UUID PROPOSAL_ID = UUID.randomUUID();

    @Autowired MockMvc mvc;
    @MockitoBean ProposalService proposals;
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
    void userCanSubmitProposalAndReceivesResponseDto() throws Exception {
        ProposalResponse response = response(ProposalStatus.SUBMITTED);
        when(proposals.submitProposal(any(), any(ProposalCreateRequest.class))).thenReturn(response);

        mvc.perform(post("/api/v1/proposals").with(asUser()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"operation":"CREATE","schemaVersion":1,"proposedData":{"name":"Centre"}}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/proposals/" + PROPOSAL_ID))
                .andExpect(jsonPath("$.id").value(PROPOSAL_ID.toString()))
                .andExpect(jsonPath("$.moderationStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.submittedByUserId").doesNotExist())
                .andExpect(jsonPath("$.reviewedByUserId").doesNotExist());
        verify(proposals).submitProposal(eq(principal(USER_ID, "USER")), any(ProposalCreateRequest.class));
    }

    @Test
    void invalidProposalRequestIsRejectedByValidationBeforeCallingService() throws Exception {
        mvc.perform(post("/api/v1/proposals").with(asUser()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"operation":"CREATE","targetResourceId":"%s","schemaVersion":1,"proposedData":{}}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest());
        verify(proposals, never()).submitProposal(any(), any());
    }

    @Test
    void rejectsInvalidSortAndPaginationForBothQueues() throws Exception {
        for (String route : new String[]{"/api/v1/proposals", "/api/v1/admin/proposals"}) {
            var actor = route.contains("/admin/") ? asAdmin() : asUser();
            mvc.perform(get(route).with(actor).param("sort", "id,asc")).andExpect(status().isBadRequest());
            mvc.perform(get(route).with(actor).param("sort", "updatedAt,wrong")).andExpect(status().isBadRequest());
            mvc.perform(get(route).with(actor).param("size", "51")).andExpect(status().isBadRequest());
            mvc.perform(get(route).with(actor).param("page", "-1")).andExpect(status().isBadRequest());
        }
    }

    @Test
    void userListBindsFilterAndPaginationParameters() throws Exception {
        when(proposals.getMyProposals(any(), eq(ProposalStatus.IN_REVIEW), any(Pageable.class)))
                .thenReturn(emptyPage());

        mvc.perform(get("/api/v1/proposals")
                        .with(asUser()).param("status", "IN_REVIEW")
                        .param("page", "2").param("size", "50").param("sort", "updatedAt,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.page.page").value(0));

        var page = org.mockito.ArgumentCaptor.forClass(Pageable.class);
        verify(proposals).getMyProposals(eq(principal(USER_ID, "USER")), eq(ProposalStatus.IN_REVIEW),
                page.capture());
        assertEquals(2, page.getValue().getPageNumber());
        assertEquals(50, page.getValue().getPageSize());
        assertEquals("updatedAt", page.getValue().getSort().getOrderFor("updatedAt").getProperty());
    }

    @Test
    void deleteHasNoBodyAndPassesOptionalReasonFromQuery() throws Exception {
        when(proposals.withdrawProposal(any(), eq(PROPOSAL_ID), eq("Doublon")))
                .thenReturn(response(ProposalStatus.WITHDRAWN));

        mvc.perform(delete("/api/v1/proposals/{proposalId}", PROPOSAL_ID)
                        .with(asUser()).param("reason", "Doublon"))
                .andExpect(status().isNoContent());

        verify(proposals).withdrawProposal(eq(principal(USER_ID, "USER")), eq(PROPOSAL_ID), eq("Doublon"));
    }

    @Test
    void userCannotAccessAdminQueueOrModerationRoutes() throws Exception {
        mvc.perform(get("/api/v1/admin/proposals").with(asUser()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/admin/proposals/{proposalId}/in-review", PROPOSAL_ID)
                        .with(asUser()).param("reason", "À examiner"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/admin/proposals/{proposalId}/review", PROPOSAL_ID)
                        .with(asUser()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"REJECTED\",\"reason\":\"Incomplet\"}"))
                .andExpect(status().isForbidden());
        verify(proposals, never()).getModerationQueue(any(), any(), any());
        verify(proposals, never()).markInReview(any(), any(), any());
        verify(proposals, never()).reviewProposal(any(), any(), any());
    }

    @Test
    void adminCanListQueueAndUseDistinctInReviewAndFinalReviewRoutes() throws Exception {
        when(proposals.getModerationQueue(any(), eq(ProposalStatus.SUBMITTED), any(Pageable.class)))
                .thenReturn(emptyPage());
        when(proposals.markInReview(any(), eq(PROPOSAL_ID), eq("À examiner")))
                .thenReturn(response(ProposalStatus.IN_REVIEW));
        when(proposals.reviewProposal(any(), eq(PROPOSAL_ID), any(ProposalReviewRequest.class)))
                .thenReturn(response(ProposalStatus.ACCEPTED));

        mvc.perform(get("/api/v1/admin/proposals").with(asAdmin()).param("status", "SUBMITTED"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/admin/proposals/{proposalId}/in-review", PROPOSAL_ID)
                        .with(asAdmin()).param("reason", "À examiner"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.moderationStatus").value("IN_REVIEW"));
        mvc.perform(post("/api/v1/admin/proposals/{proposalId}/review", PROPOSAL_ID)
                        .with(asAdmin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"ACCEPTED\",\"reason\":\"Validée\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.moderationStatus").value("ACCEPTED"));

        verify(proposals).getModerationQueue(eq(principal(ADMIN_ID, "ADMIN")),
                eq(ProposalStatus.SUBMITTED), any(Pageable.class));
    }

    @Test
    void unauthenticatedUserCannotCallProposalRoutes() throws Exception {
        mvc.perform(get("/api/v1/proposals")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/proposals")).andExpect(status().isUnauthorized());
    }

    private static PageResponse<ProposalResponse> emptyPage() {
        return new PageResponse<>(List.of(), new PageMetadata(0, 20, 0, 0, false));
    }

    private static ProposalResponse response(ProposalStatus status) {
        return new ProposalResponse(PROPOSAL_ID, ProposalOperation.CREATE, null, null,
                Map.of("name", "Centre"), (short) 1, status, Instant.parse("2026-12-17T12:00:00Z"),
                status == ProposalStatus.ACCEPTED || status == ProposalStatus.REJECTED
                        ? Instant.parse("2026-12-17T12:01:00Z") : null,
                null);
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
