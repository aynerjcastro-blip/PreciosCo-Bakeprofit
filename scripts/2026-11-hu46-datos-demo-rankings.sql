-- HU-46 (RF66) · decisión D6: datos de PRUEBA para los rankings de productos más seguidos y más buscados.
-- SOLO para bases de pruebas o de demostración. NO ejecutar en producción.
--
-- Crea 32 clientes ficticios, 13 productos ficticios («Demo ranking - ...») y les genera seguimientos y
-- búsquedas con CONTEOS CONOCIDOS, para comprobar que los dos rankings salen ordenados:
--
--   Más seguidos (D2)      Búsquedas 7 días       Búsquedas 30 días      Búsquedas 90 días
--   1 Leche entera    25   Pan tajado        20   Arroz blanco      38   Pasta espagueti   67
--   2 Arroz blanco    22   Arroz blanco      18   Café molido       32   Huevos AA x30     55
--   3 Aceite girasol  19   Azúcar blanca     15   Aceite girasol    27   Arroz blanco      48
--   4 Huevos AA x30   19   Aceite girasol    12   Pan tajado        22   Café molido       44
--   5 Azúcar blanca   16   Atún en lata       9   Azúcar blanca     20   Leche entera      44
--   6 Café molido     14   Huevos AA x30      9   Atún en lata      17   Aceite girasol    32
--   7 Pan tajado      11   Café molido        7   Huevos AA x30     15   Azúcar blanca     23
--   8 Pasta espaguet.  9   Jabón líquido      5   Jabón líquido     14   Pan tajado        23
--   9 Atún en lata     7   Leche entera       4   Leche entera      14   Jabón líquido     20
--  10 Jabón líquido    5   Pasta espagueti    3   Pasta espagueti    7   Atún en lata      19
--
--   (Top 10; quedan fuera Detergente en polvo y Papel higiénico. Los empates se desempatan por nombre.)
--
-- Qué demuestra de cada decisión:
--   · D2: hay clientes con el aviso pausado y con seguimientos bloqueados por el plan Gratuito (a partir del
--     6.º producto de cada cliente), y siguen contando. Un cliente desactivado y otro eliminado también
--     siguen productos, y NO cuentan. Un producto inactivo tiene 20 seguidores y 30 búsquedas, y NO aparece.
--   · D3: cada producto tiene búsquedas repartidas en los últimos 7, 30 y 90 días, así que el selector de
--     periodo cambia el ranking.
--
-- · No toca cuentas ni productos reales: todo cuelga de cuentas demo (contraseña centinela) y de productos
--   cuyo nombre empieza por «Demo ranking - ». Los productos demo cuelgan de una categoría hoja existente y
--   no tienen precios, así que no salen en el catálogo.
-- · Se puede ejecutar varias veces: no duplica clientes, productos ni seguimientos. Las búsquedas demo se
--   regeneran en cada ejecución (se borran y se vuelven a crear con fechas relativas a hoy). Si quieres que
--   los periodos de 7, 30 y 90 días vuelvan a coincidir con la tabla de arriba, ejecútalo de nuevo.
-- · Las cuentas demo también salen en «Clientes totales»; no las edites ni las elimines desde la pantalla,
--   deshazlas con 2026-11-hu46-datos-demo-rankings-reversion.sql.
-- · Si la base ya tiene seguimientos o búsquedas reales, esos productos compiten con los demo en el Top 10.
-- Requiere haber aplicado antes 2026-11-hu46-busquedas-productos.sql.

BEGIN;

DO $$
BEGIN
    IF to_regclass('public.product_search_events') IS NULL THEN
        RAISE EXCEPTION 'Falta aplicar primero scripts/2026-11-hu46-busquedas-productos.sql';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM public.categories c
                   WHERE c.parent_id IS NOT NULL AND c.active
                     AND NOT EXISTS (SELECT 1 FROM public.categories k WHERE k.parent_id = c.id)) THEN
        RAISE EXCEPTION 'No hay ninguna categoría hoja activa donde colgar los productos demo';
    END IF;
END $$;

-- 0. Qué se va a crear. d0_6 = búsquedas de los últimos 7 días (hoy y 6 días atrás), d7_29 = de hace 7 a 29
--    días y d30_89 = de hace 30 a 89 días. Así: 7 días = d0_6, 30 días = d0_6 + d7_29, 90 días = las tres.
CREATE TEMP TABLE demo_rankings_spec (
    pos       integer PRIMARY KEY,
    name      text    NOT NULL,
    active    boolean NOT NULL,
    followers integer NOT NULL,
    d0_6      integer NOT NULL,
    d7_29     integer NOT NULL,
    d30_89    integer NOT NULL
) ON COMMIT DROP;

INSERT INTO demo_rankings_spec (pos, name, active, followers, d0_6, d7_29, d30_89) VALUES
    (1,  'Demo ranking - Leche entera 1 L',               true,  25,  4, 10, 30),
    (2,  'Demo ranking - Arroz blanco 1 kg',              true,  22, 18, 20, 10),
    (3,  'Demo ranking - Aceite de girasol 1 L',          true,  19, 12, 15,  5),
    (4,  'Demo ranking - Huevos AA x30',                  true,  19,  9,  6, 40),
    (5,  'Demo ranking - Azúcar blanca 1 kg',             true,  16, 15,  5,  3),
    (6,  'Demo ranking - Café molido 500 g',              true,  14,  7, 25, 12),
    (7,  'Demo ranking - Pan tajado',                     true,  11, 20,  2,  1),
    (8,  'Demo ranking - Pasta espagueti 500 g',          true,   9,  3,  4, 60),
    (9,  'Demo ranking - Atún en lata',                   true,   7,  9,  8,  2),
    (10, 'Demo ranking - Jabón líquido para manos',       true,   5,  5,  9,  6),
    (11, 'Demo ranking - Detergente en polvo 1 kg',       true,   3,  2,  1,  0),
    (12, 'Demo ranking - Papel higiénico x12',            true,   2,  1,  0,  0),
    (13, 'Demo ranking - Producto inactivo (no aparece)', false, 20, 30,  0,  0);

-- 1. Clientes demo. Del 1 al 30 son clientes activos; el 31 está desactivado y el 32 eliminado (D2: sus
--    seguimientos no cuentan). Las cuentas no pueden iniciar sesión (la contraseña no es un hash válido).
INSERT INTO public.users (name, email, role, active, password, registration_date, failed_attempts, auth_provider, deleted_at)
SELECT 'Cliente demo rankings ' || lpad(n::text, 2, '0'),
       'demo-rankings-' || lpad(n::text, 2, '0') || '@preciosco.invalid',
       'USER',
       n <> 31,
       '!sin-acceso-demo-rankings',
       (((now() AT TIME ZONE 'America/Bogota')::date - (60 - n))::timestamp),
       0,
       'LOCAL',
       CASE WHEN n = 32 THEN now() END
FROM generate_series(1, 32) AS n
ON CONFLICT (email) DO NOTHING;

-- 2. Productos demo, colgados de la primera categoría hoja activa. Sin precios: no salen en el catálogo.
INSERT INTO public.products (name, category_id, active, registration_date)
SELECT s.name,
       (SELECT c.id FROM public.categories c
        WHERE c.parent_id IS NOT NULL AND c.active
          AND NOT EXISTS (SELECT 1 FROM public.categories k WHERE k.parent_id = c.id)
        ORDER BY c.id LIMIT 1),
       s.active,
       now()
FROM demo_rankings_spec s
WHERE NOT EXISTS (SELECT 1 FROM public.products p WHERE p.name = s.name);

-- 3. Seguimientos. El producto N lo siguen los clientes 1..seguidores. Cada cliente conserva sin bloqueo sus
--    5 primeros productos y el resto queda bloqueado por el plan Gratuito (blocked_by_plan), como hace la
--    aplicación; además, a algunos clientes se les pausa el aviso. Ambos casos cuentan (D2). Los clientes
--    31 (desactivado) y 32 (eliminado) siguen los 3 primeros productos, pero no cuentan.
INSERT INTO public.follows (user_id, product_id, notification_active, registration_date, alert_active_since, blocked_by_plan)
SELECT u.id,
       p.id,
       ((c.n + s.pos) % 4) <> 0,
       now() - (s.pos * interval '1 day'),
       now() - (s.pos * interval '1 day'),
       s.pos > 5
FROM demo_rankings_spec s
JOIN public.products p ON p.name = s.name
CROSS JOIN generate_series(1, 32) AS c(n)
JOIN public.users u ON u.email = 'demo-rankings-' || lpad(c.n::text, 2, '0') || '@preciosco.invalid'
WHERE c.n <= LEAST(s.followers, 30)
   OR (c.n IN (31, 32) AND s.pos IN (1, 2, 3))
ON CONFLICT (user_id, product_id) DO NOTHING;

-- 4. Búsquedas. Se borran las de los productos demo y se regeneran con fechas relativas a hoy (a las 12 del
--    día, hora de Colombia), repartidas dentro de cada tramo. Así los periodos siempre coinciden con la tabla.
DELETE FROM public.product_search_events
WHERE product_id IN (SELECT id FROM public.products WHERE name LIKE 'Demo ranking - %');

INSERT INTO public.product_search_events (product_id, searched_at)
SELECT p.id,
       LEAST(
           (((now() AT TIME ZONE 'America/Bogota')::date - w.day_ago)::timestamp + interval '12 hours')
               AT TIME ZONE 'America/Bogota',
           now() - interval '1 hour')
FROM demo_rankings_spec s
JOIN public.products p ON p.name = s.name
CROSS JOIN LATERAL (
    SELECT (i - 1) % 7 AS day_ago FROM generate_series(1, s.d0_6) AS i
    UNION ALL
    SELECT 7 + (i - 1) % 23 FROM generate_series(1, s.d7_29) AS i
    UNION ALL
    SELECT 30 + (i - 1) % 60 FROM generate_series(1, s.d30_89) AS i
) AS w;

-- 5. Comprobación automática: si algún conteo no coincide con la tabla de arriba, se cancela TODO y no queda
--    ningún dato a medias. Los seguidores se cuentan con la regla de D2 (cliente USER, activo y no eliminado)
--    y las búsquedas con las ventanas de D3 (hoy cuenta como el último día, hora de Colombia).
DO $$
DECLARE
    today    date := (now() AT TIME ZONE 'America/Bogota')::date;
    mismatch integer;
BEGIN
    SELECT count(*) INTO mismatch
    FROM demo_rankings_spec s
    JOIN public.products p ON p.name = s.name
    WHERE (SELECT count(*) FROM public.follows f
           JOIN public.users u ON u.id = f.user_id
           WHERE f.product_id = p.id AND u.role = 'USER' AND u.active AND u.deleted_at IS NULL) <> s.followers
       OR (SELECT count(*) FROM public.product_search_events e
           WHERE e.product_id = p.id
             AND e.searched_at >= ((today - 6)::timestamp AT TIME ZONE 'America/Bogota')) <> s.d0_6
       OR (SELECT count(*) FROM public.product_search_events e
           WHERE e.product_id = p.id
             AND e.searched_at >= ((today - 29)::timestamp AT TIME ZONE 'America/Bogota')) <> s.d0_6 + s.d7_29
       OR (SELECT count(*) FROM public.product_search_events e
           WHERE e.product_id = p.id
             AND e.searched_at >= ((today - 89)::timestamp AT TIME ZONE 'America/Bogota'))
           <> s.d0_6 + s.d7_29 + s.d30_89;

    IF mismatch > 0 THEN
        RAISE EXCEPTION 'Los conteos demo no coinciden con lo esperado en % productos; no se guardó nada', mismatch;
    END IF;
END $$;

COMMIT;

-- Comprobación. Debe haber 32 clientes demo, 13 productos demo, 178 seguimientos y 409 búsquedas.
SELECT count(*) AS clientes_demo FROM public.users WHERE password = '!sin-acceso-demo-rankings';
SELECT count(*) AS productos_demo FROM public.products WHERE name LIKE 'Demo ranking - %';
SELECT count(*) AS seguimientos_demo FROM public.follows f
JOIN public.users u ON u.id = f.user_id WHERE u.password = '!sin-acceso-demo-rankings';
SELECT count(*) AS busquedas_demo FROM public.product_search_events e
JOIN public.products p ON p.id = e.product_id WHERE p.name LIKE 'Demo ranking - %';

-- Ranking de más seguidos (D2), igual que la consulta del backend pero solo con productos demo.
SELECT p.name, COUNT(*) AS seguimientos
FROM public.follows f
JOIN public.users u ON u.id = f.user_id
JOIN public.products p ON p.id = f.product_id
WHERE u.role = 'USER' AND u.active AND u.deleted_at IS NULL AND p.active
  AND p.name LIKE 'Demo ranking - %'
GROUP BY p.id, p.name
ORDER BY seguimientos DESC, p.name ASC, p.id ASC
LIMIT 10;

-- Ranking de más buscados (D3) en 7, 30 y 90 días. Cambia el 7 por 30 o 90 para ver los otros periodos.
SELECT p.name, COUNT(*) AS busquedas
FROM public.product_search_events e
JOIN public.products p ON p.id = e.product_id
WHERE p.active AND p.name LIKE 'Demo ranking - %'
  AND e.searched_at >= ((((now() AT TIME ZONE 'America/Bogota')::date - (7 - 1))::timestamp) AT TIME ZONE 'America/Bogota')
GROUP BY p.id, p.name
ORDER BY busquedas DESC, p.name ASC, p.id ASC
LIMIT 10;