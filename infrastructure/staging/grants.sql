BEGIN;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO lak_runtime;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO lak_runtime;
REVOKE UPDATE, DELETE, TRUNCATE, TRIGGER ON public.audit_logs FROM lak_runtime;
REVOKE ALL ON public.flyway_schema_history FROM lak_runtime;
COMMIT;
