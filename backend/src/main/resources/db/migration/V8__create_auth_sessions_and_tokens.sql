CREATE TABLE sos.user_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ NULL,
    revocation_reason VARCHAR(32) NULL
        CHECK (revocation_reason IS NULL OR revocation_reason IN (
            'LOGOUT', 'TOKEN_REUSE', 'PASSWORD_CHANGE', 'PASSWORD_RESET', 'ACCOUNT_ANONYMIZED', 'ADMIN_ACTION'
        )),
    CONSTRAINT ck_user_sessions_expiry CHECK (
        expires_at > created_at AND expires_at <= created_at + INTERVAL '30 days'
    ),
    CONSTRAINT ck_user_sessions_revocation CHECK (
        (revoked_at IS NULL AND revocation_reason IS NULL)
        OR (revoked_at IS NOT NULL AND revocation_reason IS NOT NULL)
    )
);

CREATE INDEX ix_user_sessions_user_active
    ON sos.user_sessions (user_id, expires_at DESC) WHERE revoked_at IS NULL;

CREATE TABLE sos.refresh_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID NOT NULL REFERENCES sos.user_sessions(id) ON DELETE RESTRICT,
    token_hash VARCHAR(64) NOT NULL UNIQUE CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ NULL,
    revoked_at TIMESTAMPTZ NULL,
    CONSTRAINT ck_refresh_tokens_expiry CHECK (
        expires_at > created_at AND expires_at <= created_at + INTERVAL '7 days'
    ),
    CONSTRAINT ck_refresh_tokens_use_before_expiry CHECK (used_at IS NULL OR used_at >= created_at),
    CONSTRAINT ck_refresh_tokens_revoke_after_creation CHECK (revoked_at IS NULL OR revoked_at >= created_at)
);

CREATE INDEX ix_refresh_tokens_session ON sos.refresh_tokens (session_id, created_at DESC);
CREATE INDEX ix_refresh_tokens_active_expiry ON sos.refresh_tokens (expires_at) WHERE used_at IS NULL AND revoked_at IS NULL;

CREATE TABLE sos.password_reset_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    token_hash VARCHAR(64) NOT NULL UNIQUE CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ NULL,
    CONSTRAINT ck_password_reset_tokens_expiry CHECK (
        expires_at > created_at AND expires_at <= created_at + INTERVAL '30 minutes'
    ),
    CONSTRAINT ck_password_reset_tokens_use_before_expiry CHECK (used_at IS NULL OR used_at >= created_at)
);

CREATE INDEX ix_password_reset_tokens_user_created
    ON sos.password_reset_tokens (user_id, created_at DESC);
CREATE INDEX ix_password_reset_tokens_active_expiry
    ON sos.password_reset_tokens (expires_at) WHERE used_at IS NULL;
