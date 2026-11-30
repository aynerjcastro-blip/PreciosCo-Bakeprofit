-- HU-45 (RF65) · decisión 1: definición de «cliente activo».
-- Cliente activo = cuenta USER, activa y no eliminada, con al menos una petición autenticada en la ventana.
-- Reversión: scripts/2026-11-hu45-actividad-clientes-reversion.sql
-- Ejecutar ANTES de desplegar el backend: ddl-auto=validate falla si falta users.last_active_at.

BEGIN;

ALTER TABLE public.users
    ADD COLUMN IF NOT EXISTS last_active_at TIMESTAMPTZ;

CREATE TABLE public.user_activity_daily (
    user_id       BIGINT NOT NULL REFERENCES public.users (id) ON DELETE CASCADE,
    activity_date DATE   NOT NULL,
    PRIMARY KEY (user_id, activity_date)
);

CREATE INDEX idx_user_activity_daily_date ON public.user_activity_daily (activity_date);

CREATE INDEX idx_users_last_active_at ON public.users (last_active_at) WHERE last_active_at IS NOT NULL;

-- Solo el backend la usa: nada de acceso desde la API pública de Supabase
ALTER TABLE public.user_activity_daily ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.user_activity_daily FROM PUBLIC;

DO $$
DECLARE role_name text;
BEGIN
    FOREACH role_name IN ARRAY ARRAY['anon', 'authenticated'] LOOP
        IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = role_name) THEN
            EXECUTE format('REVOKE ALL ON public.user_activity_daily FROM %I', role_name);
        END IF;
    END LOOP;
END $$;

COMMIT;

SELECT column_name, data_type FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'user_activity_daily' ORDER BY ordinal_position;
SELECT relrowsecurity FROM pg_class WHERE oid = 'public.user_activity_daily'::regclass;
SELECT conname, contype FROM pg_constraint WHERE conrelid = 'public.user_activity_daily'::regclass;
SELECT column_name, data_type FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'users' AND column_name = 'last_active_at';