-- HU-44: las cuentas existentes conservan ambas marcas en NULL hasta su anonimización.
BEGIN;

ALTER TABLE public.users
    ADD COLUMN deleted_at TIMESTAMPTZ,
    ADD COLUMN deleted_by BIGINT;

COMMIT;
