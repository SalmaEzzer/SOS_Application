package com.sos.backend.resource.dto;

import com.sos.backend.resource.entity.ModerationStatus;
import com.sos.backend.resource.entity.PublicationStatus;
import com.sos.backend.resource.entity.VerificationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ResourceStatusChangeRequest(
    @NotNull PublicationStatus publicationStatus,
    @NotNull ModerationStatus moderationStatus,
    @NotNull VerificationStatus verificationStatus,
    @NotBlank @Size(max = 2000) String reason
) {}
