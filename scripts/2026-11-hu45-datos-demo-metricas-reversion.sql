-- Reversión de 2026-11-hu45-datos-demo-metricas.sql.
-- Elimina los clientes demo (se reconocen por su contraseña centinela) y, en cascada, su actividad.
-- No toca cuentas reales ni la actividad real registrada por el backend.

BEGIN;

-- Si alguien editó una cuenta demo desde el panel, quedó en el historial administrativo y su clave foránea
-- impediría borrarla: esas líneas se eliminan primero.
DELETE FROM public.admin_audit_log
WHERE target_user_id IN (SELECT id FROM public.users WHERE password = '!sin-acceso-demo-metricas');

-- user_activity_daily se borra sola por ON DELETE CASCADE.
DELETE FROM public.users WHERE password = '!sin-acceso-demo-metricas';

COMMIT;

SELECT count(*) AS clientes_demo_restantes FROM public.users WHERE password = '!sin-acceso-demo-metricas';