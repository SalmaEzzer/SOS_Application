package com.sos.backend.proposal.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sos.backend.common.PageResponse;
import com.sos.backend.exception.ApiException;
import com.sos.backend.proposal.dto.ProposalCreateRequest;
import com.sos.backend.proposal.dto.ProposalDecision;
import com.sos.backend.proposal.dto.ProposalResponse;
import com.sos.backend.proposal.dto.ProposalReviewRequest;
import com.sos.backend.proposal.entity.ProposalOperation;
import com.sos.backend.proposal.entity.ProposalStatus;
import com.sos.backend.proposal.entity.ResourceProposal;
import com.sos.backend.proposal.entity.ResourceProposalStatusHistory;
import com.sos.backend.proposal.mapper.ProposalMapper;
import com.sos.backend.proposal.repository.ResourceProposalRepository;
import com.sos.backend.proposal.repository.ResourceProposalStatusHistoryRepository;
import com.sos.backend.security.AuthPrincipal;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

class ProposalServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-17T12:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final UUID OTHER_ID = UUID.randomUUID();
    private static final UUID PROPOSAL_ID = UUID.randomUUID();
    private static final UUID RESOURCE_ID = UUID.randomUUID();

    private ResourceProposalRepository proposals;
    private ResourceProposalStatusHistoryRepository history;
    private JdbcTemplate jdbc;
    private ProposalService service;

    @BeforeEach
    void setUp() {
        proposals = mock(ResourceProposalRepository.class);
        history = mock(ResourceProposalStatusHistoryRepository.class);
        jdbc = mock(JdbcTemplate.class);
        service = new ProposalService(proposals, history, new ProposalMapper(), jdbc,
                Clock.fixed(NOW, ZoneOffset.UTC));
        when(proposals.save(any(ResourceProposal.class))).thenAnswer(invocation -> {
            ResourceProposal proposal = invocation.getArgument(0);
            setId(proposal, PROPOSAL_ID);
            return proposal;
        });
        when(history.save(any(ResourceProposalStatusHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void submitsCreateAndWritesInitialSubmittedHistory() {
        ProposalResponse response = service.submitProposal(user(), createRequest(
                ProposalOperation.CREATE, null, null, (short) 1));

        assertEquals(PROPOSAL_ID, response.id());
        assertEquals(ProposalOperation.CREATE, response.operation());
        assertEquals(ProposalStatus.SUBMITTED, response.moderationStatus());
        verifyInitialHistory();
    }

    @Test
    void submitsUpdateWithTargetAndPositiveBaseVersion() {
        ProposalResponse response = service.submitProposal(user(), createRequest(
                ProposalOperation.UPDATE, RESOURCE_ID, 7, (short) 1));

        assertEquals(RESOURCE_ID, response.targetResourceId());
        assertEquals(7, response.baseResourceVersion());
        verifyInitialHistory();
    }

    @Test
    void rejectsCreateWithTargetOrBaseVersion() {
        ApiException withTarget = assertThrows(ApiException.class, () -> service.submitProposal(user(),
                createRequest(ProposalOperation.CREATE, RESOURCE_ID, null, (short) 1)));
        ApiException withVersion = assertThrows(ApiException.class, () -> service.submitProposal(user(),
                createRequest(ProposalOperation.CREATE, null, 1, (short) 1)));

        assertEquals(HttpStatus.BAD_REQUEST, withTarget.getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, withVersion.getStatus());
        verify(proposals, never()).save(any());
    }

    @Test
    void rejectsUpdateWithoutTargetOrPositiveVersion() {
        ApiException missingTarget = assertThrows(ApiException.class, () -> service.submitProposal(user(),
                createRequest(ProposalOperation.UPDATE, null, 3, (short) 1)));
        ApiException missingVersion = assertThrows(ApiException.class, () -> service.submitProposal(user(),
                createRequest(ProposalOperation.UPDATE, RESOURCE_ID, null, (short) 1)));

        assertEquals(HttpStatus.BAD_REQUEST, missingTarget.getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, missingVersion.getStatus());
        verify(proposals, never()).save(any());
    }

    @Test
    void rejectsUnsupportedSchemaVersion() {
        ApiException exception = assertThrows(ApiException.class, () -> service.submitProposal(user(),
                createRequest(ProposalOperation.CREATE, null, null, (short) 2)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verify(proposals, never()).save(any());
    }

    @Test
    void proposalAuthorCanReadTheirProposal() {
        ResourceProposal proposal = proposal(ProposalStatus.SUBMITTED, ProposalOperation.CREATE, USER_ID);
        when(proposals.findById(PROPOSAL_ID)).thenReturn(Optional.of(proposal));

        assertEquals(PROPOSAL_ID, service.getProposal(user(), PROPOSAL_ID).id());
    }

    @Test
    void anotherUserCannotReadProposalAndGetsNotFound() {
        when(proposals.findById(PROPOSAL_ID)).thenReturn(Optional.of(
                proposal(ProposalStatus.SUBMITTED, ProposalOperation.CREATE, USER_ID)));

        ApiException exception = assertThrows(ApiException.class, () -> service.getProposal(otherUser(), PROPOSAL_ID));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
    }

    @Test
    void adminCanReadAnyProposal() {
        when(proposals.findById(PROPOSAL_ID)).thenReturn(Optional.of(
                proposal(ProposalStatus.SUBMITTED, ProposalOperation.CREATE, USER_ID)));

        assertEquals(PROPOSAL_ID, service.getProposal(admin(), PROPOSAL_ID).id());
    }

    @Test
    void adminMovesSubmittedProposalToInReviewAndAddsHistory() {
        ResourceProposal proposal = proposal(ProposalStatus.SUBMITTED, ProposalOperation.CREATE, USER_ID);
        when(proposals.findByIdForUpdate(PROPOSAL_ID)).thenReturn(Optional.of(proposal));

        ProposalResponse response = service.markInReview(admin(), PROPOSAL_ID, "À vérifier");

        assertEquals(ProposalStatus.IN_REVIEW, response.moderationStatus());
        assertEquals("À vérifier", response.reviewNote());
        verify(history, times(1)).save(any(ResourceProposalStatusHistory.class));
    }

    @Test
    void adminAcceptsProposalAndHistoryMatchesFinalStatus() {
        ResourceProposal proposal = proposal(ProposalStatus.IN_REVIEW, ProposalOperation.CREATE, USER_ID);
        when(proposals.findByIdForUpdate(PROPOSAL_ID)).thenReturn(Optional.of(proposal));

        ProposalResponse response = service.reviewProposal(admin(), PROPOSAL_ID,
                new ProposalReviewRequest(ProposalDecision.ACCEPTED, "Vérifiée", null));

        assertEquals(ProposalStatus.ACCEPTED, response.moderationStatus());
        assertEquals(ADMIN_ID, proposal.getReviewedByUserId());
        assertEquals(NOW, proposal.getReviewedAt());
        verify(history).save(org.mockito.ArgumentMatchers.argThat(event ->
                event.getFromStatus() == ProposalStatus.IN_REVIEW
                        && event.getToStatus() == ProposalStatus.ACCEPTED
                        && ADMIN_ID.equals(event.getChangedByUserId())
                        && "Vérifiée".equals(event.getReason())));
    }

    @Test
    void adminAcceptsUpdateOnlyWhenExpectedAndCurrentVersionsMatch() {
        ResourceProposal proposal = proposal(ProposalStatus.IN_REVIEW, ProposalOperation.UPDATE, USER_ID);
        when(proposals.findByIdForUpdate(PROPOSAL_ID)).thenReturn(Optional.of(proposal));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(RESOURCE_ID))).thenReturn(7);

        ProposalResponse response = service.reviewProposal(admin(), PROPOSAL_ID,
                new ProposalReviewRequest(ProposalDecision.ACCEPTED, "Version vérifiée", 7));

        assertEquals(ProposalStatus.ACCEPTED, response.moderationStatus());
    }

    @Test
    void rejectsUpdateAcceptanceWhenResourceVersionIsStale() {
        ResourceProposal proposal = proposal(ProposalStatus.IN_REVIEW, ProposalOperation.UPDATE, USER_ID);
        when(proposals.findByIdForUpdate(PROPOSAL_ID)).thenReturn(Optional.of(proposal));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(RESOURCE_ID))).thenReturn(8);

        ApiException exception = assertThrows(ApiException.class, () -> service.reviewProposal(admin(), PROPOSAL_ID,
                new ProposalReviewRequest(ProposalDecision.ACCEPTED, "Décision", 7)));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        assertEquals(ProposalStatus.IN_REVIEW, proposal.getModerationStatus());
    }

    @Test
    void adminRejectsProposalWithReasonAndHistory() {
        ResourceProposal proposal = proposal(ProposalStatus.IN_REVIEW, ProposalOperation.CREATE, USER_ID);
        when(proposals.findByIdForUpdate(PROPOSAL_ID)).thenReturn(Optional.of(proposal));

        ProposalResponse response = service.reviewProposal(admin(), PROPOSAL_ID,
                new ProposalReviewRequest(ProposalDecision.REJECTED, "Informations insuffisantes", null));

        assertEquals(ProposalStatus.REJECTED, response.moderationStatus());
        verify(history).save(org.mockito.ArgumentMatchers.argThat(event ->
                event.getToStatus() == ProposalStatus.REJECTED
                        && "Informations insuffisantes".equals(event.getReason())));
    }

    @Test
    void rejectsDecisionWithoutReason() {
        ApiException exception = assertThrows(ApiException.class, () -> service.reviewProposal(admin(), PROPOSAL_ID,
                new ProposalReviewRequest(ProposalDecision.REJECTED, "   ", null)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verify(proposals, never()).findByIdForUpdate(any());
    }

    @Test
    void userCannotModerate() {
        ApiException exception = assertThrows(ApiException.class,
                () -> service.markInReview(user(), PROPOSAL_ID, "Début de revue"));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        verify(proposals, never()).findByIdForUpdate(any());
    }

    @Test
    void rejectsInvalidTransitionToReviewFromInReview() {
        when(proposals.findByIdForUpdate(PROPOSAL_ID)).thenReturn(Optional.of(
                proposal(ProposalStatus.IN_REVIEW, ProposalOperation.CREATE, USER_ID)));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.markInReview(admin(), PROPOSAL_ID, "Nouvelle revue"));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(history, never()).save(any());
    }

    @Test
    void authorCanWithdrawSubmittedProposal() {
        ResourceProposal proposal = proposal(ProposalStatus.SUBMITTED, ProposalOperation.CREATE, USER_ID);
        when(proposals.findByIdForUpdate(PROPOSAL_ID)).thenReturn(Optional.of(proposal));

        ProposalResponse response = service.withdrawProposal(user(), PROPOSAL_ID, null);

        assertEquals(ProposalStatus.WITHDRAWN, response.moderationStatus());
        assertTransitionHistory(ProposalStatus.SUBMITTED, ProposalStatus.WITHDRAWN, USER_ID, null);
    }

    @Test
    void authorCanWithdrawInReviewProposal() {
        ResourceProposal proposal = proposal(ProposalStatus.IN_REVIEW, ProposalOperation.CREATE, USER_ID);
        when(proposals.findByIdForUpdate(PROPOSAL_ID)).thenReturn(Optional.of(proposal));

        assertEquals(ProposalStatus.WITHDRAWN, service.withdrawProposal(user(), PROPOSAL_ID, null)
                .moderationStatus());
        assertTransitionHistory(ProposalStatus.IN_REVIEW, ProposalStatus.WITHDRAWN, USER_ID, null);
    }

    @Test
    void anotherUserCannotWithdrawProposal() {
        when(proposals.findByIdForUpdate(PROPOSAL_ID)).thenReturn(Optional.of(
                proposal(ProposalStatus.SUBMITTED, ProposalOperation.CREATE, USER_ID)));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.withdrawProposal(otherUser(), PROPOSAL_ID, null));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatus());
        verify(history, never()).save(any());
    }

    @Test
    void adminCanWithdrawOpenProposalWithReason() {
        when(proposals.findByIdForUpdate(PROPOSAL_ID)).thenReturn(Optional.of(
                proposal(ProposalStatus.SUBMITTED, ProposalOperation.CREATE, USER_ID)));

        assertEquals(ProposalStatus.WITHDRAWN, service.withdrawProposal(admin(), PROPOSAL_ID, "Doublon")
                .moderationStatus());
        assertTransitionHistory(ProposalStatus.SUBMITTED, ProposalStatus.WITHDRAWN, ADMIN_ID, "Doublon");
    }

    @Test
    void adminCannotWithdrawWithoutReason() {
        ApiException exception = assertThrows(ApiException.class,
                () -> service.withdrawProposal(admin(), PROPOSAL_ID, null));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatus());
        verify(proposals, never()).findByIdForUpdate(any());
    }

    @Test
    void terminalProposalCannotBeWithdrawn() {
        when(proposals.findByIdForUpdate(PROPOSAL_ID)).thenReturn(Optional.of(
                proposal(ProposalStatus.ACCEPTED, ProposalOperation.CREATE, USER_ID)));

        ApiException exception = assertThrows(ApiException.class,
                () -> service.withdrawProposal(user(), PROPOSAL_ID, null));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        verify(history, never()).save(any());
    }

    @Test
    void historyIsAddedAtSubmissionAndForEveryFollowingTransition() {
        ResourceProposal proposal = proposal(ProposalStatus.SUBMITTED, ProposalOperation.CREATE, USER_ID);
        when(proposals.findByIdForUpdate(PROPOSAL_ID)).thenReturn(Optional.of(proposal));
        service.submitProposal(user(), createRequest(ProposalOperation.CREATE, null, null, (short) 1));
        service.markInReview(admin(), PROPOSAL_ID, "Revue commencée");
        service.reviewProposal(admin(), PROPOSAL_ID,
                new ProposalReviewRequest(ProposalDecision.REJECTED, "Rejet motivé", null));

        var events = org.mockito.ArgumentCaptor.forClass(ResourceProposalStatusHistory.class);
        verify(history, times(3)).save(events.capture());
        assertNull(events.getAllValues().get(0).getFromStatus());
        assertEquals(ProposalStatus.SUBMITTED, events.getAllValues().get(0).getToStatus());
        assertEquals(ProposalStatus.SUBMITTED, events.getAllValues().get(1).getFromStatus());
        assertEquals(ProposalStatus.IN_REVIEW, events.getAllValues().get(1).getToStatus());
        assertEquals(ProposalStatus.IN_REVIEW, events.getAllValues().get(2).getFromStatus());
        assertEquals(ProposalStatus.REJECTED, events.getAllValues().get(2).getToStatus());
        assertEquals(ProposalStatus.REJECTED, proposal.getModerationStatus());
        assertTrue(events.getAllValues().stream().allMatch(event -> NOW.equals(event.getChangedAt())));
    }

    @Test
    void userListUsesOwnerAndFilteredStatus() {
        Page<ResourceProposal> results = new PageImpl<>(List.of(), PageRequest.of(0, 20), 0);
        when(proposals.findAllBySubmittedByUserIdAndModerationStatus(eq(USER_ID),
                eq(ProposalStatus.REJECTED), any())).thenReturn(results);

        PageResponse<ProposalResponse> response = service.getMyProposals(user(), ProposalStatus.REJECTED,
                PageRequest.of(0, 100, Sort.by("id")));

        assertEquals(0, response.page().totalElements());
        var pageable = org.mockito.ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
        verify(proposals).findAllBySubmittedByUserIdAndModerationStatus(eq(USER_ID), eq(ProposalStatus.REJECTED),
                pageable.capture());
        assertEquals(50, pageable.getValue().getPageSize());
        assertEquals("submittedAt", pageable.getValue().getSort().getOrderFor("submittedAt").getProperty());
    }

    @Test
    void adminQueueDefaultsToOpenStatuses() {
        when(proposals.findAllByModerationStatusIn(any(), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        service.getModerationQueue(admin(), null, PageRequest.of(0, 20));

        verify(proposals).findAllByModerationStatusIn(eq(List.of(ProposalStatus.SUBMITTED,
                ProposalStatus.IN_REVIEW)), any());
    }

    private void verifyInitialHistory() {
        verify(history).save(org.mockito.ArgumentMatchers.argThat(event ->
                PROPOSAL_ID.equals(event.getProposalId()) && event.getFromStatus() == null
                        && event.getToStatus() == ProposalStatus.SUBMITTED
                        && USER_ID.equals(event.getChangedByUserId())));
    }

    private void assertTransitionHistory(ProposalStatus from, ProposalStatus to, UUID actor, String reason) {
        verify(history).save(org.mockito.ArgumentMatchers.argThat(event -> event.getFromStatus() == from
                && event.getToStatus() == to && actor.equals(event.getChangedByUserId())
                && java.util.Objects.equals(reason, event.getReason())));
    }

    private static ProposalCreateRequest createRequest(ProposalOperation operation, UUID target,
            Integer baseVersion, Short schemaVersion) {
        return new ProposalCreateRequest(operation, target, baseVersion, schemaVersion,
                new LinkedHashMap<>(Map.of("name", "Centre de santé")));
    }

    private static ResourceProposal proposal(ProposalStatus status, ProposalOperation operation, UUID ownerId) {
        ResourceProposal proposal = new ResourceProposal(ownerId, operation,
                operation == ProposalOperation.UPDATE ? RESOURCE_ID : null,
                operation == ProposalOperation.UPDATE ? 7 : null,
                Map.of("name", "Centre de santé"), (short) 1);
        setId(proposal, PROPOSAL_ID);
        if (status != ProposalStatus.SUBMITTED) {
            proposal.transitionTo(ProposalStatus.IN_REVIEW, null, NOW, "À examiner");
        }
        if (status == ProposalStatus.ACCEPTED || status == ProposalStatus.REJECTED) {
            proposal.transitionTo(status, ADMIN_ID, NOW, "Décision de test");
        } else if (status == ProposalStatus.WITHDRAWN) {
            proposal.transitionTo(ProposalStatus.WITHDRAWN, null, NOW, null);
        }
        return proposal;
    }

    private static void setId(ResourceProposal proposal, UUID id) {
        try {
            Field field = ResourceProposal.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(proposal, id);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Unable to assign a generated test proposal ID", exception);
        }
    }

    private static AuthPrincipal user() { return new AuthPrincipal(USER_ID, "user@example.test", Set.of("USER")); }
    private static AuthPrincipal admin() { return new AuthPrincipal(ADMIN_ID, "admin@example.test", Set.of("ADMIN")); }
    private static AuthPrincipal otherUser() {
        return new AuthPrincipal(OTHER_ID, "other@example.test", Set.of("USER"));
    }
}
