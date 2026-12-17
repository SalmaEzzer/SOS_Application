package com.sos.backend.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AnonymizeAccountRequest(@NotBlank @Size(max = 128) String password,
        @NotBlank @Pattern(regexp = "ANONYMIZE") String confirmation) { }
