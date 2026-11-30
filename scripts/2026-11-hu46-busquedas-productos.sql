-- HU-46 (RF66) · decisión D1: registro de búsquedas por producto.
-- Una búsqueda cuenta para un producto cuando el cliente lo abre desde los resultados de Search.
-- D4 (privacidad): solo se guarda product_id y la fecha; sin cliente, IP ni texto buscado.
-- Reversión: scripts/2026-11-hu46-busquedas-productos-reversion.sql
-- Ejecutar ANTES de desplegar el backend: ddl-auto=validate falla si falta product_search_events.

BEGIN;

CREATE TABLE public.product_search_events (
    id          BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    product_id  BIGINT      NOT NULL,
    searched_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_product_search_events_products
        FOREIGN KEY (product_id) REFERENCES public.products (id) ON DELETE CASCADE
);

-- El ranking filtra por ventana de fechas y agrupa por producto
CREATE INDEX idx_product_search_events_searched_at_product
    ON public.product_search_events (searched_at, product_id);

-- Solo el backend la usa: nada de acceso desde la API pública de Supabase
ALTER TABLE public.product_search_events ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.product_search_events FROM PUBLIC;

DO $$
DECLARE
    role_name text;
    seq_name  text := pg_get_serial_sequence('public.product_search_events', 'id');
BEGIN
    FOREACH role_name IN ARRAY ARRAY['anon', 'authenticated'] LOOP
        IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = role_name) THEN
            EXECUTE format('REVOKE ALL ON public.product_search_events FROM %I', role_name);
            IF seq_name IS NOT NULL THEN
                EXECUTE format('REVOKE ALL ON SEQUENCE %s FROM %I', seq_name, role_name);
            END IF;
        END IF;
    END LOOP;
END $$;

COMMIT;

-- Consultas de sincronización
SELECT column_name, data_type, is_nullable FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'product_search_events' ORDER BY ordinal_position;
SELECT relrowsecurity FROM pg_class WHERE oid = 'public.product_search_events'::regclass;
SELECT conname, contype FROM pg_constraint WHERE conrelid = 'public.product_search_events'::regclass;
SELECT indexname FROM pg_indexes WHERE schemaname = 'public' AND tablename = 'product_search_events';