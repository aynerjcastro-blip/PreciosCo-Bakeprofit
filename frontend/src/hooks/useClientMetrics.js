import { useCallback, useEffect, useState } from 'react';
import { getClientMetrics } from '@/api/admin';

/** Cada cuánto se vuelven a pedir las métricas mientras la pestaña está visible. */
export const METRICS_REFRESH_MS = 30_000;

/**
 * Carga las métricas de clientes activos (HU-45) y las mantiene al día sin WebSockets:
 * se vuelven a pedir solas cada 30 segundos mientras la pestaña esté visible, al volver a la
 * pestaña y cuando la pantalla llama a `refresh` (el botón de actualizar).
 *
 * - Al cambiar de periodo se muestra «cargando» y no los datos del periodo anterior.
 * - Al actualizar, los datos actuales se quedan en pantalla (`refreshing` es true), para que la
 *   gráfica no parpadee.
 * - Si una actualización falla, se conservan los últimos datos buenos y `error` trae el motivo.
 * - Con 401 o 403 (sesión vencida o sin permiso) deja de pedir solo, para no insistir en vano.
 *
 * @param {'DAY'|'WEEK'|'MONTH'} period
 * @returns {{
 *   data: object|null, error: Error|null, loading: boolean, refreshing: boolean,
 *   lastUpdated: string|null, refresh: () => void
 * }}
 */
export function useClientMetrics(period) {
    const [reloadKey, setReloadKey] = useState(0);
    // «Carga en curso» se deduce de qué petición respondió, no se guarda aparte: así no hace falta
    // cambiar estado de forma síncrona dentro del efecto
    const requestKey = `${period}:${reloadKey}`;
    const [result, setResult] = useState({ key: null, data: null, error: null });

    const refresh = useCallback(() => setReloadKey((key) => key + 1), []);

    useEffect(() => {
        const controller = new AbortController();
        getClientMetrics(period, controller.signal)
            .then((data) => setResult({ key: requestKey, data, error: null }))
            .catch((error) => {
                if (error.name === 'AbortError') return;
                // Se conservan los últimos datos buenos, pero solo si son del mismo periodo
                setResult((previous) => ({
                    key: requestKey,
                    data: previous.data?.period === period ? previous.data : null,
                    error,
                }));
            });
        // Al cambiar de periodo o actualizar se cancela la petición anterior para que no pise a la nueva
        return () => controller.abort();
    }, [period, requestKey]);

    // Sin sesión o sin permiso no tiene sentido seguir pidiendo
    const stopped = result.error?.status === 401 || result.error?.status === 403;

    // Actualización automática: un temporizador que se reinicia con cada carga (así, tras pulsar
    // «actualizar» el siguiente refresco llega 30 s después) y que no corre con la pestaña oculta
    useEffect(() => {
        if (stopped) return undefined;

        const timer = setTimeout(() => {
            if (!document.hidden) refresh();
        }, METRICS_REFRESH_MS);
        // Si la pestaña estaba oculta cuando se cumplió el plazo, al volver se actualiza de inmediato
        const onVisible = () => {
            if (!document.hidden) refresh();
        };
        document.addEventListener('visibilitychange', onVisible);

        return () => {
            clearTimeout(timer);
            document.removeEventListener('visibilitychange', onVisible);
        };
    }, [stopped, requestKey, refresh]);

    const loading = result.key !== requestKey;
    // Los datos de otro periodo no se muestran bajo el periodo nuevo
    const data = result.data?.period === period ? result.data : null;

    return {
        data,
        error: loading ? null : result.error,
        loading,
        refreshing: loading && data !== null,
        lastUpdated: data?.generatedAt ?? null,
        refresh,
    };
}