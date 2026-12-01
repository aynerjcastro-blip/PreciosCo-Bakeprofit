import { useEffect, useState } from 'react';
import { searchProducts } from '../api/products';
import { findActiveStores } from '../api/stores';
import { useSections } from './useSection';

/*
 * Datos REALES para el hero y el comparador de la landing:
 *  - UN ejemplo por sección disponible (supermercados, droguerías, cuidado facial, repuestos):
 *    el producto con más diferencia de precio entre tiendas de esa sección. searchProducts ya
 *    llega ordenado por ahorro (DP-39) y trae las ofertas de cada tienda con precio, fecha y enlace;
 *  - las tiendas activas, para los logos y el texto del hero.
 *
 * Si una sección todavía no tiene un producto comparable (una sola tienda o el mismo precio en
 * todas), su lugar lo toma el segundo mejor ejemplo de otra sección. Si las secciones no cargan,
 * se usa la búsqueda global. Promise.allSettled aprovecha lo que llegue aunque algo falle.
 */
const CANDIDATES = 12;
const SHOWN = 4;

const comparable = (p) => (p.offers?.length ?? 0) >= 2 && Number(p.maxPrice) > Number(p.minPrice);

/** Un ejemplo por sección, en el orden de las secciones; los huecos se llenan con los siguientes. */
function pickExamples(perSection) {
    const queues = perSection.map(({ section, products }) =>
        products.filter(comparable).map((p) => ({ ...p, section })));
    const picked = [];
    for (let round = 0; picked.length < SHOWN && queues.some((q) => q.length > round); round++) {
        for (const queue of queues) {
            if (picked.length < SHOWN && queue[round]) picked.push(queue[round]);
        }
    }
    return picked;
}

export function useHomeShowcase() {
    const { status: sectionsStatus, sections } = useSections();
    const [state, setState] = useState({ key: null, products: [], stores: [] });

    // Secciones con productos e id real; la clave evita repetir la petición en cada render
    const live = sections.filter((s) => s.available && s.id != null);
    const key = sectionsStatus === 'loading' ? null : live.map((s) => s.id).join(',') || 'global';

    useEffect(() => {
        if (key === null) return; // se espera a saber qué secciones hay
        const controller = new AbortController();
        const targets = key === 'global' ? [{ section: null, id: undefined }] : live.map((s) => ({ section: s, id: s.id }));

        Promise.allSettled([
            findActiveStores({ signal: controller.signal }),
            ...targets.map((t) => searchProducts({ sectionId: t.id, size: CANDIDATES }, { signal: controller.signal })),
        ]).then(([storesResult, ...productResults]) => {
            if (controller.signal.aborted) return; // la página se cerró antes de recibir la respuesta

            const perSection = productResults.map((result, i) => ({
                section: targets[i].section,
                products: result.status === 'fulfilled' ? result.value.content : [],
            }));
            const stores = storesResult.status === 'fulfilled' ? storesResult.value : [];
            setState({ key, products: pickExamples(perSection), stores });
        });

        return () => controller.abort();
        // live se deriva de key: con la misma clave son las mismas secciones
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [key]);

    const ready = state.key === key;
    return {
        status: ready ? 'ready' : 'loading',
        products: ready ? state.products : [],
        stores: ready ? state.stores : [],
    };
}
