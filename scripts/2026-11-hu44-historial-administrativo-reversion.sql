-- Reversión de 2026-11-hu44-historial-administrativo.sql.
-- Elimina la tabla y TODO el historial registrado; no se puede recuperar.
-- Retirar antes los despliegues del backend que usen AdminAuditLog.

BEGIN;

-- Al eliminar la tabla se eliminan también su secuencia y su índice.
DROP TABLE IF EXISTS public.admin_audit_log;

COMMIT;