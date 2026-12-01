-- HT-26 (RF43, RF67) · D3 y D5.
-- D3: brands.active. Una marca desactivada NO oculta sus productos; solo deja de poder asignarse
--     a productos nuevos o editados desde el panel (409). Las marcas existentes quedan activas.
-- D5 (RN-23): catalog_audit_log, historial de cambios del catálogo con responsable y fecha.
--     Sin FK a la entidad: el historial de algo eliminado sigue consultable.
--     En details van los campos que cambiaron con su valor anterior y el nuevo (no son datos personales).
-- Reversión: scripts/2026-11-ht26-catalogo-admin-reversion.sql
-- Ejecutar ANTES de desplegar el backend: ddl-auto=validate falla si falta brands.active o la tabla.

BEGIN;

ALTER TABLE public.brands
    ADD COLUMN IF NOT EXISTS active BOOLEAN NOT NULL DEFAULT true;

CREATE TABLE IF NOT EXISTS public.catalog_audit_log (
    id          BIGSERIAL     PRIMARY KEY,
    admin_id    BIGINT        NOT NULL REFERENCES public.users (id),
    entity_type VARCHAR(20)   NOT NULL
                CHECK (entity_type IN ('BRAND', 'CATEGORY', 'STORE', 'PRODUCT')),
    entity_id   BIGINT        NOT NULL,
    entity_name VARCHAR(255)  NOT NULL,
    action      VARCHAR(20)   NOT NULL
                CHECK (action IN ('CREATE', 'UPDATE', 'ACTIVATE', 'DEACTIVATE', 'DELETE')),
    details     VARCHAR(2000),
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);

-- Historial de una entidad, de lo más reciente a lo más antiguo
CREATE INDEX IF NOT EXISTS idx_catalog_audit_entity
    ON public.catalog_audit_log (entity_type, entity_id, created_at DESC, id DESC);

-- Solo el backend la usa: nada de acceso desde la API pública de Supabase
ALTER TABLE public.catalog_audit_log ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.catalog_audit_log FROM PUBLIC;
REVOKE ALL ON SEQUENCE public.catalog_audit_log_id_seq FROM PUBLIC;

DO $$
DECLARE role_name text;
BEGIN
    FOREACH role_name IN ARRAY ARRAY['anon', 'authenticated'] LOOP
        IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = role_name) THEN
            EXECUTE format('REVOKE ALL ON public.catalog_audit_log FROM %I', role_name);
            EXECUTE format('REVOKE ALL ON SEQUENCE public.catalog_audit_log_id_seq FROM %I', role_name);
        END IF;
    END LOOP;
END $$;

COMMIT;

-- Sincronización: brands.active correcta, 8 columnas en el historial y RLS activo.
SELECT EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = 'public' AND table_name = 'brands'
      AND column_name = 'active' AND data_type = 'boolean'
      AND is_nullable = 'NO' AND column_default = 'true'
) AS marcas_activo_correcto;
SELECT column_name, data_type FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'catalog_audit_log' ORDER BY ordinal_position;
SELECT relrowsecurity FROM pg_class WHERE oid = 'public.catalog_audit_log'::regclass;