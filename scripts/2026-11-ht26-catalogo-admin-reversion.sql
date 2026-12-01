-- Reversión de 2026-11-ht26-catalogo-admin.sql.
-- Elimina catalog_audit_log (se pierde TODO el historial del catálogo) y brands.active
-- (se pierde cuáles marcas estaban desactivadas). Retirar antes los despliegues del backend.

BEGIN;

DROP TABLE IF EXISTS public.catalog_audit_log;
ALTER TABLE public.brands DROP COLUMN IF EXISTS active;

COMMIT;