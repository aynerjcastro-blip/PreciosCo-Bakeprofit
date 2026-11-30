-- Reversión de 2026-11-ht26-catalogo-admin.sql.
-- Elimina brands.active: se pierde cuáles marcas estaban desactivadas; todas vuelven a poder asignarse.

BEGIN;

ALTER TABLE public.brands DROP COLUMN active;

COMMIT;
