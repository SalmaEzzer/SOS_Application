CREATE TABLE sos.favorites (
    user_id UUID NOT NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    resource_id UUID NOT NULL REFERENCES sos.resources(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, resource_id)
);

CREATE TABLE sos.resource_proposals (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    submitted_by_user_id UUID NOT NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    operation VARCHAR(12) NOT NULL CHECK (operation IN ('CREATE', 'UPDATE')),
    target_resource_id UUID NULL REFERENCES sos.resources(id) ON DELETE RESTRICT,
    base_resource_version INTEGER NULL,
    proposed_data JSONB NOT NULL CHECK (jsonb_typeof(proposed_data) = 'object'),
    schema_version SMALLINT NOT NULL DEFAULT 1 CHECK (schema_version > 0),
    moderation_status VARCHAR(16) NOT NULL DEFAULT 'SUBMITTED'
        CHECK (moderation_status IN ('SUBMITTED', 'IN_REVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN')),
    reviewed_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMPTZ NULL,
    review_note TEXT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_resource_proposals_target_matches_operation CHECK (
        (operation = 'CREATE' AND target_resource_id IS NULL AND base_resource_version IS NULL)
        OR (operation = 'UPDATE' AND target_resource_id IS NOT NULL AND base_resource_version IS NOT NULL AND base_resource_version > 0)
    ),
    CONSTRAINT ck_resource_proposals_review_matches_status CHECK (
        (moderation_status IN ('ACCEPTED', 'REJECTED') AND reviewed_by_user_id IS NOT NULL AND reviewed_at IS NOT NULL)
        OR (moderation_status NOT IN ('ACCEPTED', 'REJECTED'))
    )
);

CREATE TABLE sos.resource_proposal_status_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    proposal_id UUID NOT NULL REFERENCES sos.resource_proposals(id) ON DELETE RESTRICT,
    from_status VARCHAR(16) NULL
        CHECK (from_status IS NULL OR from_status IN ('SUBMITTED', 'IN_REVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN')),
    to_status VARCHAR(16) NOT NULL
        CHECK (to_status IN ('SUBMITTED', 'IN_REVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN')),
    changed_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reason TEXT NULL
);

CREATE TABLE sos.reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reported_by_user_id UUID NOT NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    resource_id UUID NULL REFERENCES sos.resources(id) ON DELETE RESTRICT,
    emergency_contact_id UUID NULL REFERENCES sos.emergency_contacts(id) ON DELETE RESTRICT,
    report_type VARCHAR(32) NOT NULL
        CHECK (report_type IN ('INCORRECT_INFORMATION', 'CLOSED', 'DUPLICATE', 'SAFETY_CONCERN', 'OTHER')),
    description TEXT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN'
        CHECK (status IN ('OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED')),
    assigned_to_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    resolution_note TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMPTZ NULL,
    CONSTRAINT ck_reports_exactly_one_target CHECK ((resource_id IS NOT NULL) <> (emergency_contact_id IS NOT NULL)),
    CONSTRAINT ck_reports_resolution_matches_status CHECK (
        (status IN ('RESOLVED', 'DISMISSED') AND resolved_at IS NOT NULL)
        OR (status NOT IN ('RESOLVED', 'DISMISSED') AND resolved_at IS NULL)
    )
);

CREATE TABLE sos.report_status_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    report_id UUID NOT NULL REFERENCES sos.reports(id) ON DELETE RESTRICT,
    from_status VARCHAR(16) NULL CHECK (from_status IS NULL OR from_status IN ('OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED')),
    to_status VARCHAR(16) NOT NULL CHECK (to_status IN ('OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED')),
    changed_by_user_id UUID NULL REFERENCES sos.users(id) ON DELETE RESTRICT,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reason TEXT NULL
);

CREATE INDEX ix_favorites_resource_user ON sos.favorites (resource_id, user_id);
CREATE INDEX ix_resource_proposals_moderation_queue
    ON sos.resource_proposals (moderation_status, submitted_at);
CREATE INDEX ix_resource_proposals_submitter ON sos.resource_proposals (submitted_by_user_id, submitted_at DESC);
CREATE INDEX ix_resource_proposals_target ON sos.resource_proposals (target_resource_id, submitted_at DESC)
    WHERE target_resource_id IS NOT NULL;
CREATE INDEX ix_resource_proposal_status_history ON sos.resource_proposal_status_history (proposal_id, changed_at DESC);
CREATE INDEX ix_reports_queue ON sos.reports (status, created_at);
CREATE INDEX ix_reports_resource_target ON sos.reports (resource_id, status) WHERE resource_id IS NOT NULL;
CREATE INDEX ix_reports_emergency_target ON sos.reports (emergency_contact_id, status) WHERE emergency_contact_id IS NOT NULL;
CREATE INDEX ix_reports_submitter ON sos.reports (reported_by_user_id, created_at DESC);
CREATE INDEX ix_report_status_history ON sos.report_status_history (report_id, changed_at DESC);
