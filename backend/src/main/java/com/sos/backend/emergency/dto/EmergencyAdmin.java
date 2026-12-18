package com.sos.backend.emergency.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class EmergencyAdmin {
    private EmergencyAdmin() {}

    public enum Publication { DRAFT, PUBLISHED, SUSPENDED, ARCHIVED }
    public enum Moderation { PENDING, APPROVED, REJECTED }
    public enum Verification { UNVERIFIED, PENDING, VERIFIED, EXPIRED }
    public enum Outcome { CONFIRMED, NOT_CONFIRMED, UNREACHABLE }

    public record Contact(UUID id, String phoneNumber, String publicationStatus, String moderationStatus,
                          String verificationStatus, Instant validUntil) {}
    public record Source(UUID id, String sourceName, String authority, String sourceUrl, String officialReference,
                         boolean isActive, Instant createdAt) {}

    public record Check(@NotNull UUID officialSourceId, @NotNull Outcome outcome, @NotNull Instant checkedAt,
                        @NotNull Instant validUntil, @Size(max = 2000) String referenceNote) {}
    public record Status(@NotNull Publication publicationStatus, @NotNull Moderation moderationStatus,
                         @NotNull Verification verificationStatus, @NotBlank @Size(max = 2000) String reason) {}

    // A missing nullable field preserves the previous value. An explicit null clears it.
    public static final class ContactWrite {
        @JsonSetter(nulls = Nulls.FAIL) public UUID serviceId;
        @JsonSetter(nulls = Nulls.FAIL) public UUID regionId;
        @JsonSetter(nulls = Nulls.FAIL) @Size(min = 1, max = 32) public String phoneNumber;
        private UUID cityId;
        private boolean hasCity;

        @JsonSetter("cityId")
        public void city(UUID value) { cityId = value; hasCity = true; }
        public UUID cityOr(UUID previous) { return hasCity ? cityId : previous; }
        public boolean empty() { return !hasCity && serviceId == null && regionId == null && phoneNumber == null; }
    }

    public static final class SourceWrite {
        @JsonSetter(nulls = Nulls.FAIL) @Size(min = 1, max = 200) public String sourceName;
        @JsonSetter(nulls = Nulls.FAIL) @Size(min = 1, max = 200) public String authority;
        @JsonSetter(nulls = Nulls.FAIL) public Boolean isActive;
        private boolean hasUrl;
        private boolean hasReference;
        private String url;
        private String reference;

        @JsonSetter("sourceUrl")
        public void url(String value) { hasUrl = true; url = value; }
        @JsonSetter("officialReference")
        public void reference(String value) { hasReference = true; reference = value; }
        public String urlOr(String previous) { return hasUrl ? url : previous; }
        public String referenceOr(String previous) { return hasReference ? reference : previous; }
        public boolean empty() {
            return sourceName == null && authority == null && isActive == null && !hasUrl && !hasReference;
        }
    }
}
