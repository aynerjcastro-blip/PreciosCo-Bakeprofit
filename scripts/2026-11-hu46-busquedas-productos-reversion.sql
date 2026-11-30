-- Reversión de 2026-11-hu46-busquedas-productos.sql.
-- Elimina product_search_events con TODO el historial de búsquedas; no se puede recuperar.

BEGIN;

DROP TABLE IF EXISTS public.product_search_events;

COMMIT;