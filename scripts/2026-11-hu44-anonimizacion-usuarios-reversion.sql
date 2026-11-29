-- La reversión elimina la fecha y el administrador registrados en estas columnas.
BEGIN;

ALTER TABLE public.users
    DROP COLUMN deleted_by,
    DROP COLUMN deleted_at;

COMMIT;
