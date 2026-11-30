import { useCallback, useEffect, useState } from 'react';
import { getProductRankings } from '@/api/admin';

/**
 * Carga los rankings de productos (HU-46). A diferencia de las métricas de clientes (HU-45), no hay
 * actualización automática ni tiempo real: se vuelven a pedir solo al abrir la pantalla, al cambiar
 * el periodo y cuando la pantalla llama a `refresh` (el botón de actualizar).
 *
 * - `data` es la última respuesta buena, aunque sea de otro periodo: así el ranking de seguidos, que
 *   no depende del periodo, no desaparece al cambiarlo. La pantalla decide si `data.period` coincide
 *   con el periodo elegido antes de mostrar las búsquedas.
 * - Si una carga falla, se conservan los últimos datos buenos y `error` trae el motivo.
 *
 * @param {'DAYS_7'|'DAYS_30'|'DAYS_90'} period
 * @returns {{
 *   data: object|null, error: Error|null, loading: boolean, refreshing: boolean,
 *   lastUpdated: string|null, refresh: () => void
 * }}
 */
export function useProductRankings(period) {
    const [reloadKey, setReloadKey] = useState(0);
    // «Carga en curso» se deduce de qué petición respondió, no se guarda aparte: así no hace falta
    // cambiar estado de forma síncrona dentro del efecto
    const requestKey = `${period}:${reloadKey}`;
    const [result, setResult] = useState({ key: null, data: null, error: null });

    const refresh = useCallback(() => setReloadKey((key) => key + 1), []);

    useEffect(() => {
        const controller = new AbortController();
        getProductRankings(period, controller.signal)
            .then((data) => setResult({ key: requestKey, data, error: null }))
            .catch((error) => {
                if (error.name === 'AbortError') return;
                setResult((previous) => ({ key: requestKey, data: previous.data, error }));
            });
        // Al cambiar de periodo o actualizar se cancela la petición anterior para que no pise a la nueva
        return () => controller.abort();
    }, [period, requestKey]);

    const loading = result.key !== requestKey;

    return {
        data: result.data,
        error: loading ? null : result.error,
        loading,
        refreshing: loading && result.data !== null,
        lastUpdated: result.data?.generatedAt ?? null,
        refresh,
    };
}