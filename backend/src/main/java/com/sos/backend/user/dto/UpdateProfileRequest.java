package com.sos.backend.user.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class UpdateProfileRequest {
    @Size(max = 120)
    private String displayName;
    @Size(max = 32)
    private String phone;
    @Pattern(regexp = "fr-MA|ar-MA")
    private String preferredLocale;
    private boolean displayNamePresent;
    private boolean phonePresent;
    private boolean preferredLocalePresent;

    @JsonSetter("displayName")
    public void setDisplayName(String value) { displayNamePresent = true; displayName = value; }
    @JsonSetter("phone")
    public void setPhone(String value) { phonePresent = true; phone = value; }
    @JsonSetter("preferredLocale")
    public void setPreferredLocale(String value) { preferredLocalePresent = true; preferredLocale = value; }

    public String displayName() { return displayName; }
    public String phone() { return phone; }
    public String preferredLocale() { return preferredLocale; }
    public boolean hasDisplayName() { return displayNamePresent; }
    public boolean hasPhone() { return phonePresent; }
    public boolean hasPreferredLocale() { return preferredLocalePresent; }
    public boolean hasChanges() { return displayNamePresent || phonePresent || preferredLocalePresent; }
}
