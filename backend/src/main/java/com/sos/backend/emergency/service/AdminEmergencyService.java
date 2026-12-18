package com.sos.backend.emergency.service;

import com.sos.backend.common.PageResponse;
import com.sos.backend.emergency.dto.EmergencyAdmin.*;
import com.sos.backend.emergency.repository.EmergencyWriter;
import com.sos.backend.emergency.repository.EmergencyWriter.State;
import com.sos.backend.exception.ApiException;
import java.net.URI;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AdminEmergencyService {
    private final EmergencyWriter writer;

    public AdminEmergencyService(EmergencyWriter writer) { this.writer = writer; }

    private ApiException invalid(String message) { return new ApiException(HttpStatus.BAD_REQUEST, message); }

    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public PageResponse<Source> sources(Boolean active, int page, int size, String sort) {
        return writer.sources(active, page, size, sort);
    }

    public Source source(UUID actor, UUID id, SourceWrite request) {
        writer.lockWrites();
        Source old = id == null ? null : writer.source(id);
        if (request.empty()) throw invalid("Source vide.");
        String name = request.sourceName == null && old != null ? old.sourceName() : request.sourceName;
        String authority = request.authority == null && old != null ? old.authority() : request.authority;
        if (name == null || name.isBlank() || authority == null || authority.isBlank()) {
            throw invalid("Nom et autorité obligatoires.");
        }
        String url = request.urlOr(old == null ? null : old.sourceUrl());
        if (url != null) {
            try {
                if (!URI.create(url).isAbsolute()) throw invalid("URL invalide.");
            } catch (IllegalArgumentException ex) {
                throw invalid("URL invalide.");
            }
        }
        String ref = request.referenceOr(old == null ? null : old.officialReference());
        boolean active = request.isActive != null ? request.isActive : old == null || old.isActive();
        Source saved = writer.saveSource(id, name, authority, url, ref, active);
        if (old != null && (!active || !name.equals(old.sourceName()) || !authority.equals(old.authority())
                || !Objects.equals(url, old.sourceUrl()) || !Objects.equals(ref, old.officialReference()))) {
            for (UUID contact : writer.verifiedBy(id)) {
                State previous = writer.contact(contact);
                writer.update(previous, invalidate(previous), actor, "Source modifiée ou désactivée");
            }
        }
        return saved;
    }

    private Publication withdrawn(State state) {
        return state.publication() == Publication.PUBLISHED ? Publication.SUSPENDED : state.publication();
    }

    private State invalidate(State state) {
        return new State(state.id(), state.service(), state.region(), state.city(), state.phone(), withdrawn(state),
                state.moderation(), Verification.UNVERIFIED, null, null);
    }

    public Contact contact(UUID actor, UUID id, ContactWrite request) {
        writer.lockWrites();
        var old = id == null ? null : writer.contact(id);
        if (request.empty()) throw invalid("Contact vide.");
        UUID service = request.serviceId == null && old != null ? old.service() : request.serviceId;
        UUID region = request.regionId == null && old != null ? old.region() : request.regionId;
        UUID city = request.cityOr(old == null ? null : old.city());
        String phone = request.phoneNumber == null && old != null ? old.phone() : request.phoneNumber;
        if (service == null || region == null || phone == null || phone.isBlank()) {
            throw invalid("Service, région et numéro obligatoires.");
        }
        writer.validateScope(service, region, city, false);
        if (old == null) return writer.create(service, region, city, phone, actor).view();
        if (service.equals(old.service()) && region.equals(old.region()) && Objects.equals(city, old.city())
                && phone.equals(old.phone())) return old.view();
        var changed = new State(id, service, region, city, phone, withdrawn(old), Moderation.PENDING,
                Verification.UNVERIFIED, null, null);
        return writer.update(old, changed, actor, "Coordonnées ou périmètre modifiés").view();
    }

    public record Checked(UUID eventId, Contact contact) {}

    public Checked verify(UUID actor, UUID id, Check check) {
        writer.lockWrites();
        var old = writer.contact(id);
        var source = writer.source(check.officialSourceId());
        if (!source.isActive()) throw invalid("Source inactive.");
        var now = writer.now();
        if (!check.validUntil().isAfter(check.checkedAt()) || check.checkedAt().isAfter(now)) {
            throw invalid("Dates de vérification invalides.");
        }
        boolean confirmed = check.outcome() == Outcome.CONFIRMED;
        if (confirmed && !check.validUntil().isAfter(now)) throw invalid("Confirmation expirée.");
        if (confirmed && writer.stale(id, check.checkedAt())) {
            throw ApiException.conflict("Une preuve plus récente est nécessaire.");
        }
        UUID event = writer.appendCheck(id, check, actor);
        State next = confirmed
                ? new State(id, old.service(), old.region(), old.city(), old.phone(), old.publication(),
                    old.moderation(), Verification.VERIFIED, check.checkedAt(), check.validUntil())
                : invalidate(old);
        var result = writer.update(old, next, actor, "Vérification " + check.outcome());
        return new Checked(event, result.view());
    }

    public Contact status(UUID actor, UUID id, Status request) {
        writer.lockWrites();
        var old = writer.contact(id);
        var pub = request.publicationStatus();
        var mod = request.moderationStatus();
        var verification = request.verificationStatus();
        if (old.publication() == Publication.ARCHIVED && pub != Publication.ARCHIVED) {
            throw ApiException.conflict("Réouverture d’archive non définie.");
        }
        if (old.publication() != pub && pub != Publication.PUBLISHED
                && !(old.publication() == Publication.PUBLISHED
                     && (pub == Publication.SUSPENDED || pub == Publication.ARCHIVED))) {
            throw ApiException.conflict("Transition de publication non prévue.");
        }
        if (verification == Verification.VERIFIED && old.verification() != Verification.VERIFIED) {
            throw ApiException.conflict("Enregistrer une nouvelle vérification officielle.");
        }
        if (verification != old.verification() && !(
                (verification == Verification.PENDING && old.verification() != Verification.PENDING)
                || (verification == Verification.EXPIRED && old.verification() == Verification.VERIFIED)
                || (verification == Verification.UNVERIFIED && old.verification() == Verification.PENDING))) {
            throw ApiException.conflict("Transition de vérification invalide.");
        }
        if (pub == Publication.PUBLISHED) {
            writer.validateScope(old.service(), old.region(), old.city(), true);
            if (mod != Moderation.APPROVED || verification != Verification.VERIFIED || !writer.validProof(old)) {
                throw ApiException.conflict("Publication impossible sans approbation et preuve officielle valide.");
            }
        }
        boolean retain = verification == Verification.VERIFIED || verification == Verification.EXPIRED;
        var next = new State(id, old.service(), old.region(), old.city(), old.phone(), pub, mod, verification,
                retain ? old.verified() : null, retain ? old.until() : null);
        return writer.update(old, next, actor, request.reason()).view();
    }
}
