import { useEffect, useState } from 'react';
import { findActiveStores } from '@/api/stores';
import { findBestSavings, searchProducts } from '@/api/products';

/*
 * Datos extra para la página de sección:
 *  - tiendas activas de esta sección (chips de confianza: "Comparamos en Farmatodo, La Rebaja…")
 *  - mejores ahorros por subcategoría (ahorro destacado + productos con más ahorro)
 *  - respaldo: si la sección todavía no tiene productos en varias tiendas (no hay ahorro que
 *    calcular, como repuestos al empezar), algunos de sus productos con su precio, marca y
 *    referencia. Así la página no queda vacía y no se inventa un ahorro.
 *
 * Se dispara solo cuando la sección tiene id real (ya existe en la base).
 * Las peticiones van en paralelo con Promise.allSettled: si una falla, se usa lo que llegó.
 */

const SHOWN = 4;

/**
 * @param {number|null} sectionId — id de la categoría raíz; null si la sección no existe aún
 * @returns {{stores: Array<{id: number, name: string}>, topSaving: object|null,
 *            popular: Array, popularKind: 'savings'|'catalog',
 *            detailStatus: 'idle'|'loading'|'ready'}}
 */
export function useSectionDetail(sectionId) {
    const [state, setState] = useState({
        sectionId: null,
        stores: [],
        topSaving: null,
        popular: [],
        popularKind: 'savings',
    });

    useEffect(() => {
        // Sin id real no hay nada que pedir (sección "Próximamente")
        if (!sectionId) return;

        const controller = new AbortController();
        const { signal } = controller;

        Promise.allSettled([
            findActiveStores({ sectionId, signal }),
            findBestSavings({ sectionId, limit: SHOWN }, { signal }),
        ]).then(async ([storesResult, savingsResult]) => {
            if (signal.aborted) return;

            const stores = storesResult.status === 'fulfilled' ? storesResult.value : [];

            // findBestSavings devuelve Array<BestSavingsGroup>, cada grupo con .products[]
            const groups = savingsResult.status === 'fulfilled' ? savingsResult.value : [];
            const allProducts = groups.flatMap((g) => g.products);
            allProducts.sort((a, b) => (b.savingsPct ?? 0) - (a.savingsPct ?? 0));

            if (allProducts.length > 0) {
                const topSaving = allProducts[0];
                const popular = allProducts.filter((p) => p.id !== topSaving.id).slice(0, SHOWN);
                setState({ sectionId, stores, topSaving, popular, popularKind: 'savings' });
                return;
            }

            // Sin ahorros: productos de la sección (la búsqueda trae marca y referencia)
            let catalog = [];
            try {
                const result = await searchProducts({ sectionId, size: SHOWN }, { signal });
                catalog = result.content ?? [];
            } catch (error) {
                if (error.name === 'AbortError') return;
            }
            if (signal.aborted) return;
            setState({ sectionId, stores, topSaving: null, popular: catalog, popularKind: 'catalog' });
        });

        return () => controller.abort();
    }, [sectionId]);

    const empty = { stores: [], topSaving: null, popular: [], popularKind: 'savings' };
    if (!sectionId) {
        return { detailStatus: 'idle', ...empty };
    }

    if (state.sectionId !== sectionId) {
        return { detailStatus: 'loading', ...empty };
    }

    return { ...state, detailStatus: 'ready' };
}
