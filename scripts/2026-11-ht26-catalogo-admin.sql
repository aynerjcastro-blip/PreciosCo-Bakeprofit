-- HT-26 (RF43, RF67) · D3: las marcas se pueden activar y desactivar desde el panel.
-- brands.active: una marca desactivada NO oculta sus productos; solo deja de poder asignarse a
-- productos nuevos o editados desde el panel (409). El procesador de scrapers no la mira.
-- Las marcas existentes quedan activas.
-- D5 suma a este mismo script la tabla catalog_audit_log (historial del catálogo).
-- Reversión: scripts/2026-11-ht26-catalogo-admin-reversion.sql
-- Ejecutar ANTES de desplegar el backend: ddl-auto=validate falla si falta brands.active.

BEGIN;

ALTER TABLE public.brands
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT true;

COMMIT;

-- Sincronización: comprueba el tipo, la obligatoriedad y el valor inicial.
SELECT EXISTS (
    SELECT 1
    FROM information_schema.columns
    WHERE table_schema = 'public' AND table_name = 'brands'
      AND column_name = 'active' AND data_type = 'boolean'
      AND is_nullable = 'NO' AND column_default = 'true'
) AS marcas_activo_correcto;
