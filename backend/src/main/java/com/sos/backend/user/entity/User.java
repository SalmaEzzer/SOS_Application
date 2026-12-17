package com.sos.backend.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "users", schema = "sos")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(length = 320)
    private String email;

    @Column(name = "password_hash")
    private String passwordHash;

    @Column(name = "display_name", length = 120)
    private String displayName;

    @Column(length = 32)
    private String phone;

    @Column(name = "preferred_locale", nullable = false, length = 5)
    private String preferredLocale = "fr-MA";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private UserStatus status = UserStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "anonymized_at")
    private Instant anonymizedAt;

    @ManyToMany
    @JoinTable(name = "user_roles", schema = "sos",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();

    protected User() { }

    public User(String email, String passwordHash, String displayName, String preferredLocale) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.preferredLocale = preferredLocale;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void addRole(Role role) { roles.add(role); }
    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getDisplayName() { return displayName; }
    public String getPhone() { return phone; }
    public String getPreferredLocale() { return preferredLocale; }
    public UserStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Set<Role> getRoles() { return Set.copyOf(roles); }

    public void updateProfile(String displayName, String phone, String preferredLocale) {
        this.displayName = displayName;
        this.phone = phone;
        this.preferredLocale = preferredLocale;
        this.updatedAt = Instant.now();
    }

    public void changePassword(String passwordHash) { this.passwordHash = passwordHash; this.updatedAt = Instant.now(); }

    public void anonymize(Instant now) {
        email = null;
        passwordHash = null;
        displayName = null;
        phone = null;
        status = UserStatus.ANONYMIZED;
        anonymizedAt = now;
        updatedAt = now;
    }
}
