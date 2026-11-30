-- Reversión de 2026-11-hu45-actividad-clientes.sql.
-- Elimina user_activity_daily y users.last_active_at con TODO el historial; no se puede recuperar.

BEGIN;

DROP TABLE IF EXISTS public.user_activity_daily;

ALTER TABLE public.users DROP COLUMN IF EXISTS last_active_at;

COMMIT;