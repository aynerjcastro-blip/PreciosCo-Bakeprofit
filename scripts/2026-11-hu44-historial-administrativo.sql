-- HU-44 (SCRUM-335) · RN-23 y RF48: historial de acciones del administrador sobre cuentas de clientes.
-- Guarda quién hizo qué sobre qué cuenta y cuándo. En details solo van los NOMBRES de los campos que
-- cambiaron, nunca sus valores: la eliminación anonimiza la cuenta y el historial no debe conservar datos personales.
-- Reversión: scripts/2026-11-hu44-historial-administrativo-reversion.sql
-- Ejecutar ANTES de desplegar el backend: el entity AdminAuditLog mapea esta tabla y ddl-auto=validate falla sin ella.

BEGIN;

CREATE TABLE public.admin_audit_log (
    id             BIGSERIAL    PRIMARY KEY,
    admin_id       BIGINT       NOT NULL REFERENCES public.users (id),
    target_user_id BIGINT       NOT NULL REFERENCES public.users (id),
    action         VARCHAR(20)  NOT NULL
                   CHECK (action IN ('CREATE', 'UPDATE', 'ACTIVATE', 'DEACTIVATE', 'DELETE')),
    details        VARCHAR(255),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Consulta del historial de una cuenta, de lo más reciente a lo más antiguo
CREATE INDEX idx_admin_audit_target ON public.admin_audit_log (target_user_id, created_at DESC, id DESC);

-- Solo el backend la usa: nada de acceso desde la API pública de Supabase
ALTER TABLE public.admin_audit_log ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.admin_audit_log FROM PUBLIC;
REVOKE ALL ON SEQUENCE public.admin_audit_log_id_seq FROM PUBLIC;

DO $$
DECLARE role_name text;
BEGIN
    FOREACH role_name IN ARRAY ARRAY['anon', 'authenticated'] LOOP
        IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = role_name) THEN
            EXECUTE format('REVOKE ALL ON public.admin_audit_log FROM %I', role_name);
            EXECUTE format('REVOKE ALL ON SEQUENCE public.admin_audit_log_id_seq FROM %I', role_name);
        END IF;
    END LOOP;
END $$;

COMMIT;

-- Sincronización: debe devolver 6 columnas, relrowsecurity = true y 4 restricciones (PK, 2 FK, CHECK).
SELECT column_name, data_type FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'admin_audit_log' ORDER BY ordinal_position;
SELECT relrowsecurity FROM pg_class WHERE oid = 'public.admin_audit_log'::regclass;
SELECT conname, contype FROM pg_constraint WHERE conrelid = 'public.admin_audit_log'::regclass;