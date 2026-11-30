-- Reversión de 2026-11-hu46-datos-demo-rankings.sql.
-- Elimina los clientes demo (se reconocen por su contraseña centinela), los productos demo (su nombre empieza
-- por «Demo ranking - ») y todo lo que cuelga de ellos: seguimientos y búsquedas.
-- No toca cuentas ni productos reales. Los seguimientos o búsquedas reales que alguien haya hecho sobre un
-- producto demo también se borran, porque ese producto deja de existir.

BEGIN;

-- Si alguien editó una cuenta demo desde el panel, quedó en el historial administrativo y su clave foránea
-- impediría borrarla: esas líneas se eliminan primero.
DELETE FROM public.admin_audit_log
WHERE target_user_id IN (SELECT id FROM public.users WHERE password = '!sin-acceso-demo-rankings');

-- Por si algún aviso de precio llegó a generarse para una cuenta o un producto demo
DELETE FROM public.notifications
WHERE user_id IN (SELECT id FROM public.users WHERE password = '!sin-acceso-demo-rankings')
   OR product_id IN (SELECT id FROM public.products WHERE name LIKE 'Demo ranking - %');

DELETE FROM public.product_search_events
WHERE product_id IN (SELECT id FROM public.products WHERE name LIKE 'Demo ranking - %');

DELETE FROM public.follows
WHERE user_id IN (SELECT id FROM public.users WHERE password = '!sin-acceso-demo-rankings')
   OR product_id IN (SELECT id FROM public.products WHERE name LIKE 'Demo ranking - %');

DELETE FROM public.products WHERE name LIKE 'Demo ranking - %';

DELETE FROM public.users WHERE password = '!sin-acceso-demo-rankings';

COMMIT;

SELECT count(*) AS clientes_demo_restantes FROM public.users WHERE password = '!sin-acceso-demo-rankings';
SELECT count(*) AS productos_demo_restantes FROM public.products WHERE name LIKE 'Demo ranking - %';