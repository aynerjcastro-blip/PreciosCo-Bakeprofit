import { useEffect, useState } from 'react';
import { findBestSavings, searchProducts } from '@/api/products';
import { findActiveStores } from '@/api/stores';
import { useSections } from '@/hooks/useSection';
import { sectionKey } from '@/config/section';

/*
 * Datos para la página Explorar.
 *
 * Fuentes en paralelo (Promise.allSettled para degradación elegante):
 *  1. Secciones (del caché de módulo de useSections: nunca duplica la petición)
 *  2. Best-savings cross-sección (sin sectionId → trae todas)
 *  3. Tiendas activas (sin sectionId → todas)
 *  4. Productos por tienda: hasta STORES_PER_SECTION tiendas DE CADA sección, para que ninguna
 *     sección quede fuera de "En las tiendas hoy" por estar al final de la lista
 *  5. Respaldo por sección: si una sección todavía no tiene productos en varias tiendas (sin
 *     ahorro que mostrar, como repuestos al empezar), sus productos más recientes de la búsqueda
 *
 * Los productos se agrupan por tienda y por sección para las vistas de la página.
 */

/** Tiendas por sección que se muestran; se pide una más por si alguna no tiene productos */
const STORES_PER_SECTION = 2;
/** Productos por tienda */
const PRODUCTS_PER_STORE = 4;
/** Productos de respaldo por sección sin ahorros */
const FALLBACK_PER_SECTION = 8;

async function fetchStoreProducts(store, signal) {
    const result = await searchProducts({ storeIds: [store.id], size: PRODUCTS_PER_STORE }, { signal });
    return { store, products: result.content ?? [] };
}

/** La sección (de config) a la que pertenece la tienda, por el nombre de su categoría raíz. */
export function sectionOfStore(store, sections) {
    return sections.find((s) => sectionKey(s.rootName) === sectionKey(store.category ?? '')) ?? null;
}

/** Hasta `perSection` tiendas de cada sección, en el orden de las secciones. */
function balancedStores(stores, sections, perSection) {
    const picked = sections.flatMap((section) =>
        stores.filter((store) => sectionOfStore(store, sections) === section).slice(0, perSection));
    const others = stores.filter((store) => !sectionOfStore(store, sections)).slice(0, perSection);
    return [...picked, ...others];
}

/** Un producto de la búsqueda con la misma forma que los de best-savings (sin ahorro). */
function asCard(product, sectionId) {
    return {
        id: product.id,
        name: product.name,
        imageUrl: product.imageUrl,
        minPrice: product.minPrice,
        maxPrice: product.maxPrice,
        storeCount: product.storeCount ?? product.offers?.length ?? 1,
        savingsPct: 0,
        sectionId,
    };
}

/**
 * @returns {{
 *   status: 'loading'|'ready',
 *   sections: Array,
 *   savingsBySection: Map<number, Array>,
 *   fallbackBySection: Map<number, Array>,
 *   allSavings: Array,
 *   storeGroups: Array<{store: {id,name,category}, section: object|null, products: Array}>,
 *   stores: Array,
 * }}
 */
export function useExplore() {
    const { status: sectionsStatus, sections } = useSections();
    const [state, setState] = useState({
        key: null,
        allSavings: [],
        savingsBySection: new Map(),
        fallbackBySection: new Map(),
        storeGroups: [],
        stores: [],
    });

    const live = sections.filter((s) => s.available && s.id != null);
    const key = sectionsStatus === 'loading' ? null : live.map((s) => s.id).join(',') || 'none';

    useEffect(() => {
        if (key === null) return;
        const controller = new AbortController();
        const { signal } = controller;

        Promise.allSettled([
            findBestSavings({ limit: 8 }, { signal }),
            findActiveStores({ signal }),
        ]).then(async ([savingsResult, storesResult]) => {
            if (signal.aborted) return;

            const groups = savingsResult.status === 'fulfilled' ? savingsResult.value : [];
            const stores = storesResult.status === 'fulfilled' ? storesResult.value : [];

            // 1) Aplanar todos los productos con su sectionId para poder filtrar por tab
            const allProducts = groups.flatMap((g) =>
                g.products.map((p) => ({ ...p, sectionId: g.sectionId, sectionName: g.sectionName })),
            );
            allProducts.sort((a, b) => (b.savingsPct ?? 0) - (a.savingsPct ?? 0));

            // 2) Agrupar por sección
            const bySection = new Map();
            for (const p of allProducts) {
                if (!bySection.has(p.sectionId)) bySection.set(p.sectionId, []);
                bySection.get(p.sectionId).push(p);
            }

            // 3) Productos por tienda (balanceado por sección) y respaldo de secciones sin ahorros
            const withoutSavings = live.filter((s) => !(bySection.get(s.id)?.length));
            const [storeResults, fallbackResults] = await Promise.all([
                Promise.allSettled(balancedStores(stores, sections, STORES_PER_SECTION + 1)
                    .map((s) => fetchStoreProducts(s, signal))),
                Promise.allSettled(withoutSavings
                    .map((s) => searchProducts({ sectionId: s.id, size: FALLBACK_PER_SECTION }, { signal }))),
            ]);
            if (signal.aborted) return;

            // Las primeras STORES_PER_SECTION tiendas CON productos de cada sección
            const shownPerSection = new Map();
            const storeGroups = storeResults
                .filter((r) => r.status === 'fulfilled' && r.value.products.length > 0)
                .map((r) => ({ ...r.value, section: sectionOfStore(r.value.store, sections) }))
                .filter((g) => {
                    const slug = g.section?.slug ?? 'otras';
                    const shown = shownPerSection.get(slug) ?? 0;
                    shownPerSection.set(slug, shown + 1);
                    return shown < STORES_PER_SECTION;
                });

            const fallback = new Map();
            fallbackResults.forEach((r, i) => {
                const section = withoutSavings[i];
                const products = r.status === 'fulfilled' ? r.value.content ?? [] : [];
                if (products.length > 0) fallback.set(section.id, products.map((p) => asCard(p, section.id)));
            });

            setState({
                key,
                allSavings: allProducts,
                savingsBySection: bySection,
                fallbackBySection: fallback,
                storeGroups,
                stores,
            });
        });

        return () => controller.abort();
        // live y sections se derivan de key: con la misma clave son las mismas secciones
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [key]);

    const ready = state.key === key && key !== null;
    return {
        status: ready ? 'ready' : 'loading',
        sections,
        allSavings: ready ? state.allSavings : [],
        savingsBySection: ready ? state.savingsBySection : new Map(),
        fallbackBySection: ready ? state.fallbackBySection : new Map(),
        storeGroups: ready ? state.storeGroups : [],
        stores: ready ? state.stores : [],
    };
}
