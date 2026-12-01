import { useEffect, useState } from 'react';
import { getCatalogItem, listAllCatalog, listCatalog } from '@/api/admin';

const EMPTY_OPTIONS = { sections: [], leaves: [], brands: [] };

const byName = (a, b) => a.name.localeCompare(b.name, 'es');

/**
 * Carga la página de una entidad del catálogo que piden los filtros (HT-26, D7). Se vuelve a pedir cuando
 * cambia un filtro, la página o `reloadKey` (que la pantalla sube tras crear, editar o cambiar algo).
 * Mientras llega la respuesta se siguen mostrando los datos anteriores (`loading` es true).
 *
 * @returns {{data: object|null, error: Error|null, loading: boolean}}
 */
export function useCatalogList(entity, filters, page, reloadKey) {
    // «Carga en curso» se deduce de qué petición respondió, no se guarda aparte
    const requestKey = JSON.stringify([entity, filters, page, reloadKey]);
    const [result, setResult] = useState({ key: null, data: null, error: null });

    useEffect(() => {
        const [currentEntity, currentFilters, currentPage] = JSON.parse(requestKey);
        const controller = new AbortController();
        listCatalog(currentEntity, { ...currentFilters, page: currentPage }, controller.signal)
            .then((data) => setResult({ key: requestKey, data, error: null }))
            .catch((error) => {
                if (error.name !== 'AbortError') setResult({ key: requestKey, data: null, error });
            });
        // Al cambiar de filtro se cancela la petición anterior para que no pise a la nueva
        return () => controller.abort();
    }, [requestKey]);

    const loading = result.key !== requestKey;
    return { data: result.data, error: loading ? null : result.error, loading };
}

/**
 * Detalle de un registro del catálogo, con los conteos de sus relaciones y los avisos (HT-26, D6).
 * Con `id` nulo no pide nada.
 *
 * @returns {{item: object|null, error: Error|null, loading: boolean}}
 */
export function useCatalogItem(entity, id) {
    const enabled = id !== null && id !== undefined;
    const requestKey = JSON.stringify([entity, id]);
    const [result, setResult] = useState({ key: null, item: null, error: null });

    useEffect(() => {
        if (!enabled) return undefined;
        const [currentEntity, currentId] = JSON.parse(requestKey);
        const controller = new AbortController();
        getCatalogItem(currentEntity, currentId, controller.signal)
            .then((item) => setResult({ key: requestKey, item, error: null }))
            .catch((error) => {
                if (error.name !== 'AbortError') setResult({ key: requestKey, item: null, error });
            });
        return () => controller.abort();
    }, [enabled, requestKey]);

    const loading = enabled && result.key !== requestKey;
    return { item: result.item, error: loading ? null : result.error, loading };
}

/**
 * Listas de opciones para filtros y formularios, completas y ordenadas por nombre: secciones raíz, categorías
 * hoja y marcas. Solo se piden las que la pantalla necesita.
 *
 * @param {{sections?: boolean, leaves?: boolean, brands?: boolean}} needs
 * @returns {{options: {sections: object[], leaves: object[], brands: object[]}, error: Error|null, loading: boolean}}
 */
export function useCatalogOptions(needs, reloadKey) {
    const requestKey = JSON.stringify([needs, reloadKey]);
    const [result, setResult] = useState({ key: null, data: null, error: null });

    useEffect(() => {
        const [wanted] = JSON.parse(requestKey);
        const controller = new AbortController();
        const { signal } = controller;
        Promise.all([
            wanted.sections ? listAllCatalog('categories', { level: 'ROOT' }, signal) : [],
            wanted.leaves ? listAllCatalog('categories', { level: 'LEAF' }, signal) : [],
            wanted.brands ? listAllCatalog('brands', {}, signal) : [],
        ])
            .then(([sections, leaves, brands]) => setResult({
                key: requestKey,
                data: {
                    sections: [...sections].sort(byName),
                    leaves: [...leaves].sort(byName),
                    brands: [...brands].sort(byName),
                },
                error: null,
            }))
            .catch((error) => {
                if (error.name !== 'AbortError') setResult({ key: requestKey, data: null, error });
            });
        return () => controller.abort();
    }, [requestKey]);

    const loading = result.key !== requestKey;
    return { options: result.data ?? EMPTY_OPTIONS, error: loading ? null : result.error, loading };
}