-- HU-45 (RF65) · decisión 6: datos de PRUEBA para las métricas de clientes activos.
-- SOLO para bases de pruebas o de demostración. NO ejecutar en producción.
--
-- Crea 40 clientes ficticios («Cliente demo 01» ... «Cliente demo 40») y les genera un año de actividad
-- (user_activity_daily) con crecimiento a lo largo del año y menos movimiento en fines de semana, para
-- que la gráfica se vea llena. También deja a 3 clientes «en línea ahora» (actividad en los últimos 5 min).
--
-- · No toca cuentas reales: todo cuelga de cuentas demo que se reconocen por su contraseña centinela.
--   Esas cuentas no pueden iniciar sesión (la contraseña no es un hash válido).
-- · Se puede ejecutar varias veces: no duplica nada y agrega los días que falten hasta hoy.
-- · «En línea ahora» dura solo 5 minutos: vuelve a ejecutar el script justo antes de la demostración.
-- · Las cuentas demo también salen en la lista de «Clientes totales»; no las edites ni las elimines
--   desde la pantalla, deshazlas con 2026-11-hu45-datos-demo-metricas-reversion.sql.
-- Requiere haber aplicado antes 2026-11-hu45-actividad-clientes.sql.

BEGIN;

DO $$
BEGIN
    IF to_regclass('public.user_activity_daily') IS NULL THEN
        RAISE EXCEPTION 'Falta aplicar primero scripts/2026-11-hu45-actividad-clientes.sql';
    END IF;
END $$;

-- 1. Clientes demo. Se registran repartidos a lo largo del último año (el 1 hace ~360 días, el 40 hace ~9),
--    así el número de clientes activos crece con el tiempo.
INSERT INTO public.users (name, email, role, active, password, registration_date, failed_attempts, auth_provider)
SELECT 'Cliente demo ' || lpad(n::text, 2, '0'),
       'demo-metricas-' || lpad(n::text, 2, '0') || '@preciosco.invalid',
       'USER',
       true,
       '!sin-acceso-demo-metricas',
       (((now() AT TIME ZONE 'America/Bogota')::date - (360 - (n - 1) * 9))::timestamp),
       0,
       'LOCAL'
FROM generate_series(1, 40) AS n
ON CONFLICT (email) DO NOTHING;

-- 2. Un año de actividad. Cada cliente tiene una frecuencia propia (entre 15 % y 63 % de los días) y entra
--    menos en fines de semana. El resultado es siempre el mismo para el mismo cliente y día.
INSERT INTO public.user_activity_daily (user_id, activity_date)
SELECT u.id, d::date
FROM public.users u
CROSS JOIN LATERAL generate_series(
        u.registration_date::date::timestamp,
        (now() AT TIME ZONE 'America/Bogota')::date::timestamp,
        interval '1 day') AS d
WHERE u.password = '!sin-acceso-demo-metricas'
  AND u.role = 'USER'
  AND (abs(hashtext(u.id::text || ':' || d::date::text)::bigint) % 100)
      < (15 + (u.id % 5) * 12) * CASE WHEN extract(isodow FROM d) >= 6 THEN 0.6 ELSE 1 END
ON CONFLICT (user_id, activity_date) DO NOTHING;

-- 3. Última actividad de cada cliente demo: las 9 p. m. (hora de Colombia) de su último día con actividad,
--    sin pasar de «hace una hora» para que nadie quede con una hora futura ni cuente como en línea...
UPDATE public.users u
SET last_active_at = LEAST(
        ((m.last_day + 1)::timestamp AT TIME ZONE 'America/Bogota') - interval '3 hours',
        now() - interval '1 hour')
FROM (SELECT user_id, max(activity_date) AS last_day
      FROM public.user_activity_daily GROUP BY user_id) m
WHERE m.user_id = u.id
  AND u.password = '!sin-acceso-demo-metricas';

-- 4. ...salvo 5 clientes: 3 «en línea ahora» (hace 1, 2 y 4 minutos) y 2 que entraron hace 20 y 45 minutos
--    (no cuentan como en línea). Los 5 tienen actividad también hoy.
WITH recent(email, minutes_ago) AS (
    VALUES ('demo-metricas-40@preciosco.invalid', 1),
           ('demo-metricas-39@preciosco.invalid', 2),
           ('demo-metricas-38@preciosco.invalid', 4),
           ('demo-metricas-37@preciosco.invalid', 20),
           ('demo-metricas-36@preciosco.invalid', 45)
), touched AS (
    UPDATE public.users u
    SET last_active_at = now() - (r.minutes_ago * interval '1 minute')
    FROM recent r
    WHERE u.email = r.email
    RETURNING u.id
)
INSERT INTO public.user_activity_daily (user_id, activity_date)
SELECT id, (now() AT TIME ZONE 'America/Bogota')::date FROM touched
ON CONFLICT (user_id, activity_date) DO NOTHING;

COMMIT;

-- Comprobación. Debe haber 40 clientes demo, cientos de filas de actividad y 3 en línea ahora.
SELECT count(*) AS clientes_demo FROM public.users WHERE password = '!sin-acceso-demo-metricas';
SELECT count(*) AS filas_de_actividad FROM public.user_activity_daily a
JOIN public.users u ON u.id = a.user_id WHERE u.password = '!sin-acceso-demo-metricas';
SELECT count(*) AS en_linea_ahora FROM public.users
WHERE role = 'USER' AND active AND deleted_at IS NULL AND last_active_at >= now() - interval '5 minutes';