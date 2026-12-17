CREATE TABLE sos.emergency_services (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(48) NOT NULL UNIQUE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_emergency_services_code_nonblank CHECK (btrim(code) <> '')
);

CREATE TABLE sos.emergency_service_translations (
    emergency_service_id UUID NOT NULL REFERENCES sos.emergency_services(id) ON DELETE RESTRICT,
    locale VARCHAR(5) NOT NULL CHECK (locale IN ('fr-MA', 'ar-MA')),
    name VARCHAR(120) NOT NULL CHECK (btrim(name) <> ''),
    description TEXT NULL,
    PRIMARY KEY (emergency_service_id, locale)
);

CREATE TABLE sos.official_emergency_sources (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_name VARCHAR(200) NOT NULL CHECK (btrim(source_name) <> ''),
    authority VARCHAR(200) NOT NULL CHECK (btrim(authority) <> ''),
    source_url TEXT NULL,
    official_reference TEXT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_official_emergency_sources UNIQUE (authority, source_name, source_url)
);

CREATE TABLE sos.emergency_contacts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    emergency_service_id UUID NOT NULL REFERENCES sos.emergency_services(id) ON DELETE RESTRICT,
    region_id UUID NOT NULL REFERENCES sos.regions(id) ON DELETE RESTRICT,
    city_id UUID NULL,
    phone_number VARCHAR(32) NOT NULL CHECK (btrim(phone_number) <> ''),
    publication_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (publication_status IN ('DRAFT', 'PUBLISHED', 'SUSPENDED', 'ARCHIVED')),
    moderation_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (moderation_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    verification_status VARCHAR(20) NOT NULL DEFAULT 'UNVERIFIED'
        CHECK (verification_status IN ('UNVERIFIED', 'PENDING', 'VERIFIED', 'EXPIRED')),
    verified_at TIMESTAMPTZ NULL,
    valid_until TIMESTAMPTZ NULL,
    created_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    updated_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    published_at TIMESTAMPTZ NULL,
    archived_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_emergency_contacts_city_region
        FOREIGN KEY (city_id, region_id) REFERENCES sos.cities(id, region_id) ON DELETE RESTRICT,
    CONSTRAINT ck_emergency_contacts_published_approved CHECK (
        publication_status <> 'PUBLISHED' OR moderation_status = 'APPROVED'
    ),
    CONSTRAINT ck_emergency_contacts_published_verified CHECK (
        publication_status <> 'PUBLISHED' OR verification_status = 'VERIFIED'
    ),
    CONSTRAINT ck_emergency_contacts_verified_date CHECK (
        verification_status <> 'VERIFIED' OR (verified_at IS NOT NULL AND valid_until IS NOT NULL)
    ),
    CONSTRAINT ck_emergency_contacts_publish_date CHECK (
        publication_status <> 'PUBLISHED' OR published_at IS NOT NULL
    ),
    CONSTRAINT ck_emergency_contacts_archive_date CHECK (
        publication_status <> 'ARCHIVED' OR archived_at IS NOT NULL
    )
);

CREATE TABLE sos.emergency_contact_verifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    emergency_contact_id UUID NOT NULL REFERENCES sos.emergency_contacts(id) ON DELETE RESTRICT,
    official_source_id UUID NOT NULL REFERENCES sos.official_emergency_sources(id) ON DELETE RESTRICT,
    outcome VARCHAR(16) NOT NULL CHECK (outcome IN ('CONFIRMED', 'NOT_CONFIRMED', 'UNREACHABLE')),
    checked_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    valid_until TIMESTAMPTZ NOT NULL,
    checked_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    reference_note TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_emergency_contact_verification_expiry CHECK (valid_until > checked_at)
);

CREATE TABLE sos.emergency_contact_status_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    emergency_contact_id UUID NOT NULL REFERENCES sos.emergency_contacts(id) ON DELETE RESTRICT,
    from_publication_status VARCHAR(20) NULL
        CHECK (from_publication_status IS NULL OR from_publication_status IN ('DRAFT', 'PUBLISHED', 'SUSPENDED', 'ARCHIVED')),
    to_publication_status VARCHAR(20) NOT NULL
        CHECK (to_publication_status IN ('DRAFT', 'PUBLISHED', 'SUSPENDED', 'ARCHIVED')),
    from_moderation_status VARCHAR(20) NULL
        CHECK (from_moderation_status IS NULL OR from_moderation_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    to_moderation_status VARCHAR(20) NOT NULL
        CHECK (to_moderation_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    from_verification_status VARCHAR(20) NULL
        CHECK (from_verification_status IS NULL OR from_verification_status IN ('UNVERIFIED', 'PENDING', 'VERIFIED', 'EXPIRED')),
    to_verification_status VARCHAR(20) NOT NULL
        CHECK (to_verification_status IN ('UNVERIFIED', 'PENDING', 'VERIFIED', 'EXPIRED')),
    changed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    changed_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    reason TEXT NULL
);

CREATE INDEX ix_emergency_contacts_scope_status
    ON sos.emergency_contacts (region_id, city_id, emergency_service_id, publication_status);
CREATE INDEX ix_emergency_contacts_public_verified
    ON sos.emergency_contacts (region_id, city_id, emergency_service_id, valid_until)
    WHERE publication_status = 'PUBLISHED' AND moderation_status = 'APPROVED'
        AND verification_status = 'VERIFIED';
CREATE INDEX ix_emergency_verification_history
    ON sos.emergency_contact_verifications (emergency_contact_id, checked_at DESC);
CREATE INDEX ix_emergency_contact_status_history
    ON sos.emergency_contact_status_history (emergency_contact_id, changed_at DESC);
