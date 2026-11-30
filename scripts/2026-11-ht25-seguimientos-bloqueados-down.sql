BEGIN;

ALTER TABLE public.follows DROP COLUMN blocked_by_plan;

COMMIT;
