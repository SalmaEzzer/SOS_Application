CREATE TABLE sos.resource_contact_verifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    resource_contact_id UUID NOT NULL REFERENCES sos.resource_contacts(id) ON DELETE RESTRICT,
    source_id UUID NOT NULL REFERENCES sos.verification_sources(id) ON DELETE RESTRICT,
    outcome VARCHAR(16) NOT NULL CHECK (outcome IN ('CONFIRMED', 'NOT_CONFIRMED', 'UNREACHABLE')),
    checked_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    valid_until TIMESTAMPTZ NULL,
    checked_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    notes TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_resource_contact_verification_expiry CHECK (
        valid_until IS NULL OR valid_until > checked_at
    )
);

CREATE INDEX ix_resource_contact_verification_history
    ON sos.resource_contact_verifications (resource_contact_id, checked_at DESC);
