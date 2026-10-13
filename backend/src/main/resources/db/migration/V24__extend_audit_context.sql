ALTER TABLE audit_logs
    ADD COLUMN scope_type VARCHAR(16) NOT NULL DEFAULT 'UNKNOWN',
    ADD COLUMN cinema_id UUID REFERENCES cinemas(id) ON DELETE RESTRICT,
    ADD COLUMN request_id VARCHAR(64),
    ADD CONSTRAINT chk_audit_scope CHECK (
        (scope_type='CINEMA' AND cinema_id IS NOT NULL)
        OR (scope_type IN ('GLOBAL','UNKNOWN') AND cinema_id IS NULL)),
    ADD CONSTRAINT chk_audit_request_id CHECK (
        request_id IS NULL OR request_id ~ '^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$');
CREATE INDEX idx_audit_cinema_time ON audit_logs(cinema_id,created_at DESC,id DESC);
CREATE INDEX idx_audit_entity_time ON audit_logs(entity_type,entity_id,created_at DESC,id DESC);
CREATE INDEX idx_audit_request_id ON audit_logs(request_id) WHERE request_id IS NOT NULL;
CREATE FUNCTION reject_audit_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Audit evidence is immutable' USING ERRCODE='42501';
END;
$$;
CREATE TRIGGER audit_logs_immutable BEFORE UPDATE OR DELETE ON audit_logs
    FOR EACH ROW EXECUTE FUNCTION reject_audit_mutation();
