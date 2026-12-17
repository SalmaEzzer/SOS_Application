CREATE TABLE sos.resources (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    city_id UUID NOT NULL REFERENCES sos.cities(id) ON DELETE RESTRICT,
    publication_status VARCHAR(20) NOT NULL DEFAULT 'DRAFT'
        CHECK (publication_status IN ('DRAFT', 'PUBLISHED', 'SUSPENDED', 'ARCHIVED')),
    moderation_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (moderation_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    verification_status VARCHAR(20) NOT NULL DEFAULT 'UNVERIFIED'
        CHECK (verification_status IN ('UNVERIFIED', 'PENDING', 'VERIFIED', 'EXPIRED')),
    latitude NUMERIC(9, 6) NULL,
    longitude NUMERIC(9, 6) NULL,
    time_zone VARCHAR(64) NOT NULL DEFAULT 'Africa/Casablanca',
    created_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    updated_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    published_at TIMESTAMPTZ NULL,
    archived_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_resources_coordinates_pair CHECK ((latitude IS NULL) = (longitude IS NULL)),
    CONSTRAINT ck_resources_latitude CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_resources_longitude CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180),
    CONSTRAINT ck_resources_published_is_approved CHECK (
        publication_status <> 'PUBLISHED' OR moderation_status = 'APPROVED'
    ),
    CONSTRAINT ck_resources_publish_date CHECK (
        publication_status <> 'PUBLISHED' OR published_at IS NOT NULL
    ),
    CONSTRAINT ck_resources_archive_date CHECK (
        publication_status <> 'ARCHIVED' OR archived_at IS NOT NULL
    )
);

CREATE TABLE sos.resource_translations (
    resource_id UUID NOT NULL REFERENCES sos.resources(id) ON DELETE RESTRICT,
    locale VARCHAR(5) NOT NULL CHECK (locale IN ('fr-MA', 'ar-MA')),
    name VARCHAR(200) NOT NULL CHECK (btrim(name) <> ''),
    description TEXT NULL,
    address_text TEXT NULL,
    accessibility_notes TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (resource_id, locale)
);

CREATE TABLE sos.resource_categories (
    resource_id UUID NOT NULL REFERENCES sos.resources(id) ON DELETE RESTRICT,
    category_id UUID NOT NULL REFERENCES sos.categories(id) ON DELETE RESTRICT,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (resource_id, category_id)
);

CREATE TABLE sos.resource_contacts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    resource_id UUID NOT NULL REFERENCES sos.resources(id) ON DELETE RESTRICT,
    contact_type VARCHAR(16) NOT NULL CHECK (contact_type IN ('PHONE', 'EMAIL', 'WEBSITE')),
    value VARCHAR(500) NOT NULL CHECK (btrim(value) <> ''),
    label VARCHAR(120) NULL,
    is_public BOOLEAN NOT NULL DEFAULT TRUE,
    verification_status VARCHAR(20) NOT NULL DEFAULT 'UNVERIFIED'
        CHECK (verification_status IN ('UNVERIFIED', 'PENDING', 'VERIFIED', 'EXPIRED')),
    verified_at TIMESTAMPTZ NULL,
    valid_until TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_resource_contacts_verified_at CHECK (
        verification_status <> 'VERIFIED' OR verified_at IS NOT NULL
    )
);

CREATE TABLE sos.resource_opening_hours (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    resource_id UUID NOT NULL REFERENCES sos.resources(id) ON DELETE RESTRICT,
    day_of_week SMALLINT NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    opens_at TIME NOT NULL,
    closes_at TIME NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_resource_hours_positive_interval CHECK (closes_at > opens_at),
    CONSTRAINT uq_resource_hours_interval UNIQUE (resource_id, day_of_week, opens_at)
);

CREATE TABLE sos.resource_schedule_exceptions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    resource_id UUID NOT NULL REFERENCES sos.resources(id) ON DELETE RESTRICT,
    exception_date DATE NOT NULL,
    closed_all_day BOOLEAN NOT NULL DEFAULT FALSE,
    opens_at TIME NULL,
    closes_at TIME NULL,
    note VARCHAR(240) NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_resource_schedule_exception_interval CHECK (
        (closed_all_day AND opens_at IS NULL AND closes_at IS NULL)
        OR (NOT closed_all_day AND opens_at IS NOT NULL AND closes_at IS NOT NULL AND closes_at > opens_at)
    )
);

CREATE UNIQUE INDEX uq_resource_schedule_closed_day
    ON sos.resource_schedule_exceptions (resource_id, exception_date)
    WHERE closed_all_day;
CREATE UNIQUE INDEX uq_resource_schedule_exception_interval
    ON sos.resource_schedule_exceptions (resource_id, exception_date, opens_at)
    WHERE NOT closed_all_day;

CREATE TABLE sos.verification_sources (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_type VARCHAR(24) NOT NULL CHECK (source_type IN ('OFFICIAL', 'RESOURCE_OPERATOR', 'OTHER')),
    name VARCHAR(200) NOT NULL CHECK (btrim(name) <> ''),
    authority VARCHAR(200) NULL,
    source_url TEXT NULL,
    reference_note TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_verification_sources_identity UNIQUE (source_type, name, source_url)
);

CREATE TABLE sos.resource_verifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    resource_id UUID NOT NULL REFERENCES sos.resources(id) ON DELETE RESTRICT,
    source_id UUID NOT NULL REFERENCES sos.verification_sources(id) ON DELETE RESTRICT,
    outcome VARCHAR(16) NOT NULL CHECK (outcome IN ('CONFIRMED', 'NOT_CONFIRMED', 'UNREACHABLE')),
    checked_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    valid_until TIMESTAMPTZ NULL,
    checked_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    notes TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE sos.resource_versions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    resource_id UUID NOT NULL REFERENCES sos.resources(id) ON DELETE RESTRICT,
    version_number INTEGER NOT NULL CHECK (version_number > 0),
    schema_version SMALLINT NOT NULL CHECK (schema_version > 0),
    snapshot JSONB NOT NULL CHECK (jsonb_typeof(snapshot) = 'object'),
    change_reason TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    CONSTRAINT uq_resource_versions_number UNIQUE (resource_id, version_number)
);

CREATE TABLE sos.resource_status_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    resource_id UUID NOT NULL REFERENCES sos.resources(id) ON DELETE RESTRICT,
    from_publication_status VARCHAR(20) NULL
        CHECK (from_publication_status IS NULL OR from_publication_status IN ('DRAFT', 'PUBLISHED', 'SUSPENDED', 'ARCHIVED')),
    to_publication_status VARCHAR(20) NOT NULL
        CHECK (to_publication_status IN ('DRAFT', 'PUBLISHED', 'SUSPENDED', 'ARCHIVED')),
    from_moderation_status VARCHAR(20) NULL
        CHECK (from_moderation_status IS NULL OR from_moderation_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    to_moderation_status VARCHAR(20) NOT NULL
        CHECK (to_moderation_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    changed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    changed_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    reason TEXT NULL
);

CREATE INDEX ix_resources_city_publication ON sos.resources (city_id, publication_status);
CREATE INDEX ix_resources_published ON sos.resources (city_id, id) WHERE publication_status = 'PUBLISHED';
CREATE INDEX ix_resource_categories_category ON sos.resource_categories (category_id, resource_id);
CREATE INDEX ix_resource_contacts_resource_type ON sos.resource_contacts (resource_id, contact_type);
CREATE INDEX ix_resource_hours_resource_day ON sos.resource_opening_hours (resource_id, day_of_week, opens_at);
CREATE INDEX ix_resource_verifications_history ON sos.resource_verifications (resource_id, checked_at DESC);
CREATE INDEX ix_resource_versions_history ON sos.resource_versions (resource_id, version_number DESC);
CREATE INDEX ix_resource_status_history ON sos.resource_status_history (resource_id, changed_at DESC);
