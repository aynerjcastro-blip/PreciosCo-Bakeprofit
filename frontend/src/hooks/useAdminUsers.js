import { useEffect, useState } from 'react';
import { listUsers } from '@/api/admin';

/**
 * Carga la página de clientes que piden los filtros. Se vuelve a pedir cuando cambia un filtro,
 * la página o `reloadKey` (que la pantalla sube tras crear, editar o cambiar el estado de alguien).
 *
 * Mientras llega la respuesta se siguen mostrando los datos anteriores (`loading` es true), para
 * que la tabla no parpadee al escribir en el buscador.
 *
 * @returns {{data: object|null, error: Error|null, loading: boolean}}
 */
export function useAdminUsers({ q, active, plan }, page, reloadKey) {
    // «Carga en curso» se deduce de qué petición respondió, no se guarda aparte: así no hace falta
    // cambiar estado de forma síncrona dentro del efecto
    const requestKey = JSON.stringify([q, active, plan, page, reloadKey]);
    const [result, setResult] = useState({ key: null, data: null, error: null });

    useEffect(() => {
        const controller = new AbortController();
        listUsers({ q, active, plan, page }, controller.signal)
            .then((data) => setResult({ key: requestKey, data, error: null }))
            .catch((error) => {
                if (error.name !== 'AbortError') setResult({ key: requestKey, data: null, error });
            });
        // Al cambiar de filtro se cancela la petición anterior para que no pise a la nueva
        return () => controller.abort();
    }, [q, active, plan, page, requestKey]);

    const loading = result.key !== requestKey;
    return { data: result.data, error: loading ? null : result.error, loading };
}