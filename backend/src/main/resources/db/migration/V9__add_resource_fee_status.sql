ALTER TABLE sos.resources
    ADD COLUMN fee_status VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN'
    CONSTRAINT ck_resources_fee_status CHECK (fee_status IN ('FREE', 'PAID', 'PARTIALLY_FREE', 'UNKNOWN'));

CREATE INDEX ix_resources_fee_status ON sos.resources (fee_status) WHERE publication_status = 'PUBLISHED';
