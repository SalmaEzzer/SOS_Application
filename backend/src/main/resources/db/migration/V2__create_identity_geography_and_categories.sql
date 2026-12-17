CREATE TABLE sos.regions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(32) NOT NULL UNIQUE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_regions_code_nonblank CHECK (btrim(code) <> '')
);

CREATE TABLE sos.region_translations (
    region_id UUID NOT NULL REFERENCES sos.regions(id) ON DELETE RESTRICT,
    locale VARCHAR(5) NOT NULL CHECK (locale IN ('fr-MA', 'ar-MA')),
    name VARCHAR(160) NOT NULL CHECK (btrim(name) <> ''),
    PRIMARY KEY (region_id, locale)
);

CREATE TABLE sos.cities (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    region_id UUID NOT NULL REFERENCES sos.regions(id) ON DELETE RESTRICT,
    code VARCHAR(64) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_cities_region_code UNIQUE (region_id, code),
    CONSTRAINT uq_cities_id_region UNIQUE (id, region_id),
    CONSTRAINT ck_cities_code_nonblank CHECK (btrim(code) <> '')
);

CREATE TABLE sos.city_translations (
    city_id UUID NOT NULL REFERENCES sos.cities(id) ON DELETE RESTRICT,
    locale VARCHAR(5) NOT NULL CHECK (locale IN ('fr-MA', 'ar-MA')),
    name VARCHAR(160) NOT NULL CHECK (btrim(name) <> ''),
    PRIMARY KEY (city_id, locale)
);

CREATE TABLE sos.categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    parent_id UUID NULL REFERENCES sos.categories(id) ON DELETE RESTRICT,
    code VARCHAR(64) NOT NULL UNIQUE,
    sort_order SMALLINT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_categories_code_nonblank CHECK (btrim(code) <> ''),
    CONSTRAINT ck_categories_not_own_parent CHECK (parent_id IS NULL OR parent_id <> id)
);

CREATE TABLE sos.category_translations (
    category_id UUID NOT NULL REFERENCES sos.categories(id) ON DELETE RESTRICT,
    locale VARCHAR(5) NOT NULL CHECK (locale IN ('fr-MA', 'ar-MA')),
    name VARCHAR(120) NOT NULL CHECK (btrim(name) <> ''),
    description TEXT NULL,
    PRIMARY KEY (category_id, locale)
);

CREATE TABLE sos.users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(320) NULL,
    password_hash VARCHAR(255) NULL,
    display_name VARCHAR(120) NULL,
    phone VARCHAR(32) NULL,
    preferred_locale VARCHAR(5) NOT NULL DEFAULT 'fr-MA'
        CHECK (preferred_locale IN ('fr-MA', 'ar-MA')),
    status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'SUSPENDED', 'ANONYMIZED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    anonymized_at TIMESTAMPTZ NULL,
    CONSTRAINT ck_users_identity_matches_status CHECK (
        (status = 'ANONYMIZED' AND email IS NULL AND password_hash IS NULL AND anonymized_at IS NOT NULL)
        OR (status IN ('ACTIVE', 'SUSPENDED') AND email IS NOT NULL AND password_hash IS NOT NULL AND anonymized_at IS NULL)
    ),
    CONSTRAINT ck_users_email_nonblank CHECK (email IS NULL OR btrim(email) <> ''),
    CONSTRAINT ck_users_password_hash_nonblank CHECK (password_hash IS NULL OR btrim(password_hash) <> '')
);

CREATE UNIQUE INDEX uq_users_email_ci ON sos.users (lower(email)) WHERE email IS NOT NULL;

CREATE TABLE sos.roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code VARCHAR(16) NOT NULL UNIQUE CHECK (code IN ('USER', 'ADMIN')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO sos.roles (code) VALUES ('USER'), ('ADMIN');

CREATE TABLE sos.user_roles (
    user_id UUID NOT NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    role_id UUID NOT NULL REFERENCES sos.roles(id) ON DELETE RESTRICT,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    assigned_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    PRIMARY KEY (user_id, role_id),
    CONSTRAINT ck_user_roles_not_self_assigned CHECK (assigned_by_user_id IS NULL OR assigned_by_user_id <> user_id)
);

CREATE INDEX ix_cities_region_active ON sos.cities (region_id, is_active);
CREATE INDEX ix_categories_parent_sort ON sos.categories (parent_id, sort_order);
