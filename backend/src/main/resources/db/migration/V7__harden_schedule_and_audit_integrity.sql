DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM sos.resource_schedule_exceptions
        GROUP BY resource_id, exception_date
        HAVING bool_or(closed_all_day) AND bool_or(NOT closed_all_day)
    ) THEN
        RAISE EXCEPTION 'Conflicting closed-day and opening-interval exceptions exist; resolve them before V7';
    END IF;
END
$$;

CREATE TABLE sos.resource_schedule_exception_days (
    resource_id UUID NOT NULL REFERENCES sos.resources(id) ON DELETE RESTRICT,
    exception_date DATE NOT NULL,
    closed_all_day BOOLEAN NOT NULL,
    note VARCHAR(240) NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (resource_id, exception_date),
    CONSTRAINT uq_resource_schedule_exception_day_state
        UNIQUE (resource_id, exception_date, closed_all_day)
);

CREATE TABLE sos.resource_schedule_exception_intervals (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    resource_id UUID NOT NULL,
    exception_date DATE NOT NULL,
    closed_all_day BOOLEAN NOT NULL DEFAULT FALSE CHECK (closed_all_day = FALSE),
    opens_at TIME NOT NULL,
    closes_at TIME NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_resource_schedule_exception_interval_positive CHECK (closes_at > opens_at),
    CONSTRAINT fk_resource_schedule_exception_interval_day
        FOREIGN KEY (resource_id, exception_date, closed_all_day)
        REFERENCES sos.resource_schedule_exception_days (resource_id, exception_date, closed_all_day)
        ON DELETE RESTRICT,
    CONSTRAINT uq_resource_schedule_exception_interval_start
        UNIQUE (resource_id, exception_date, opens_at)
);

INSERT INTO sos.resource_schedule_exception_days (
    resource_id, exception_date, closed_all_day, note, created_at
)
SELECT resource_id, exception_date, bool_or(closed_all_day), min(note), min(created_at)
FROM sos.resource_schedule_exceptions
GROUP BY resource_id, exception_date;

INSERT INTO sos.resource_schedule_exception_intervals (
    resource_id, exception_date, closed_all_day, opens_at, closes_at, created_at
)
SELECT resource_id, exception_date, FALSE, opens_at, closes_at, created_at
FROM sos.resource_schedule_exceptions
WHERE NOT closed_all_day;

ALTER TABLE sos.resource_schedule_exceptions RENAME TO resource_schedule_exceptions_legacy;
COMMENT ON TABLE sos.resource_schedule_exceptions_legacy IS
    'Preserved by V7 for migration traceability; write new schedule exceptions to the normalized day and interval tables.';

CREATE INDEX ix_schedule_exception_days_date
    ON sos.resource_schedule_exception_days (exception_date, resource_id);
CREATE INDEX ix_schedule_exception_intervals_day
    ON sos.resource_schedule_exception_intervals (resource_id, exception_date, opens_at);

ALTER TABLE sos.resource_contacts
    ADD CONSTRAINT ck_resource_contacts_valid_until_after_verification
    CHECK (valid_until IS NULL OR verified_at IS NULL OR valid_until > verified_at);

ALTER TABLE sos.resource_verifications
    ADD CONSTRAINT ck_resource_verifications_valid_until_after_check
    CHECK (valid_until IS NULL OR valid_until > checked_at);

ALTER TABLE sos.resource_contact_verifications
    ADD CONSTRAINT ck_resource_contact_verifications_valid_until_after_check
    CHECK (valid_until IS NULL OR valid_until > checked_at);

ALTER TABLE sos.emergency_contacts
    ADD CONSTRAINT ck_emergency_contacts_valid_until_after_verification
    CHECK (valid_until IS NULL OR verified_at IS NULL OR valid_until > verified_at);

CREATE FUNCTION sos.reject_audit_mutation() RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'Table %.% is append-only; add a corrective event instead', TG_TABLE_SCHEMA, TG_TABLE_NAME;
END;
$$;

CREATE TRIGGER trg_resource_verifications_append_only
    BEFORE UPDATE OR DELETE ON sos.resource_verifications
    FOR EACH ROW EXECUTE FUNCTION sos.reject_audit_mutation();
CREATE TRIGGER trg_resource_contact_verifications_append_only
    BEFORE UPDATE OR DELETE ON sos.resource_contact_verifications
    FOR EACH ROW EXECUTE FUNCTION sos.reject_audit_mutation();
CREATE TRIGGER trg_resource_versions_append_only
    BEFORE UPDATE OR DELETE ON sos.resource_versions
    FOR EACH ROW EXECUTE FUNCTION sos.reject_audit_mutation();
CREATE TRIGGER trg_resource_status_history_append_only
    BEFORE UPDATE OR DELETE ON sos.resource_status_history
    FOR EACH ROW EXECUTE FUNCTION sos.reject_audit_mutation();
CREATE TRIGGER trg_emergency_contact_verifications_append_only
    BEFORE UPDATE OR DELETE ON sos.emergency_contact_verifications
    FOR EACH ROW EXECUTE FUNCTION sos.reject_audit_mutation();
CREATE TRIGGER trg_emergency_contact_status_history_append_only
    BEFORE UPDATE OR DELETE ON sos.emergency_contact_status_history
    FOR EACH ROW EXECUTE FUNCTION sos.reject_audit_mutation();
CREATE TRIGGER trg_resource_proposal_status_history_append_only
    BEFORE UPDATE OR DELETE ON sos.resource_proposal_status_history
    FOR EACH ROW EXECUTE FUNCTION sos.reject_audit_mutation();
CREATE TRIGGER trg_report_status_history_append_only
    BEFORE UPDATE OR DELETE ON sos.report_status_history
    FOR EACH ROW EXECUTE FUNCTION sos.reject_audit_mutation();
