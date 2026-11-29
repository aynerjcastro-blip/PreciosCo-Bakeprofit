BEGIN;

ALTER TABLE public.follows
    ADD COLUMN blocked_by_plan BOOLEAN NOT NULL DEFAULT false;

COMMIT;

-- Sincronización: comprueba el tipo, la obligatoriedad y el valor inicial.
SELECT EXISTS (
    SELECT 1
    FROM information_schema.columns
    WHERE table_schema = 'public' AND table_name = 'follows'
      AND column_name = 'blocked_by_plan' AND data_type = 'boolean'
      AND is_nullable = 'NO' AND column_default = 'false'
) AS bloqueo_por_plan_correcto;
