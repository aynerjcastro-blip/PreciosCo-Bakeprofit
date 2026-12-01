/*
 * Convierte el historial de precios (HT-27) en los datos de la gráfica.
 *
 * Cada periodo de precio vale desde su fecha de registro (from) hasta la última vez que se vio
 * (lastSeen). La gráfica es escalonada: el precio se mantiene plano y salta al cambiar. Si el
 * backend marca continuesToNext = false, la tienda no se observó durante más tiempo que el umbral
 * y la línea se corta (valor null) en lugar de inventar el precio de ese tiempo.
 *
 * Todas las series comparten un mismo arreglo de puntos (uno por cada instante en que alguna
 * tienda empieza, termina o corta un periodo); en cada instante, cada tienda tiene su precio
 * vigente o null.
 */

/** Las fechas llegan sin zona («2026-11-20T10:00:00»): se leen como hora local. */
export function toMillis(iso) {
    return new Date(iso).getTime();
}

/** Precio de una tienda en el instante t, o null si no hay dato (antes, después o en un hueco). */
export function valueAt(periods, t) {
    for (let i = 0; i < periods.length; i++) {
        const p = periods[i];
        const start = toMillis(p.from);
        const end = toMillis(p.lastSeen);
        if (t >= start && t <= end) return Number(p.value);
        const next = periods[i + 1];
        // Entre el fin de este periodo y el inicio del siguiente: sigue valiendo si no hay hueco
        if (next && p.continuesToNext && t > end && t < toMillis(next.from)) return Number(p.value);
    }
    return null;
}

/** Clave de cada tienda en los puntos de la gráfica. */
export function seriesKey(storeId) {
    return `s${storeId}`;
}

/**
 * @param {Array<{storeId: number, periods: Array}>} stores
 * @param {number|null} rangeStart inicio del rango en ms (null = desde el primer precio)
 * @returns {{points: Array<object>, domain: [number, number]}}
 */
export function buildChartData(stores, rangeStart) {
    const instants = new Set();
    for (const store of stores) {
        store.periods.forEach((p, i) => {
            const start = Math.max(toMillis(p.from), rangeStart ?? -Infinity);
            const end = Math.max(toMillis(p.lastSeen), start);
            instants.add(start);
            instants.add(end);
            // Justo después del fin de un periodo seguido de hueco: aquí la línea se corta
            if (!p.continuesToNext && i < store.periods.length - 1) instants.add(end + 1);
        });
    }

    const sorted = [...instants].sort((a, b) => a - b);
    const points = sorted.map((t) => {
        const point = { t };
        for (const store of stores) {
            point[seriesKey(store.storeId)] = valueAt(store.periods, t);
        }
        return point;
    });

    const first = sorted[0] ?? Date.now();
    const last = sorted[sorted.length - 1] ?? Date.now();
    return { points, domain: [rangeStart ?? first, Math.max(last, rangeStart ?? last)] };
}

/**
 * Filas de la tabla: un periodo por fila, del más reciente al más antiguo.
 * @returns {Array<object>}
 */
export function tableRows(stores) {
    return stores
        .flatMap((store) => store.periods.map((p) => ({ ...p, storeId: store.storeId, storeName: store.storeName })))
        .sort((a, b) => toMillis(b.from) - toMillis(a.from) || b.priceId - a.priceId);
}

/** Hasta 8 tiendas con color propio (paleta categórica en orden fijo, nunca ciclada en la práctica). */
export const MAX_SERIES = 8;

/** Variable CSS del color de la serie n (0..7), definida en PriceHistoryChart.module.css. */
export function seriesColor(index) {
    return `var(--series-${(index % MAX_SERIES) + 1})`;
}

/**
 * Cifras clave del historial (tarjetas de la página).
 *
 * - Precio vigente de una tienda: su último periodo, si se vio dentro del umbral de huecos antes del
 *   final del rango (si no, la tienda dejó de reportar y no cuenta como vigente).
 * - Variación: precio más bajo vigente frente al precio más bajo al inicio del rango.
 *
 * @param {Array} stores series del backend
 * @param {{from: string|null, to: string, gapThresholdHours: number}} meta
 * @returns {{lowestNow: {value: number, storeName: string}|null, storesNow: number, storesTotal: number,
 *            change: {from: number, to: number, ratio: number}|null,
 *            rangeMin: {value: number, storeName: string, date: string}|null,
 *            rangeMax: {value: number, storeName: string, date: string}|null}}
 */
export function summarize(stores, { from, to, gapThresholdHours }) {
    const endOfRange = toMillis(`${to}T23:59:59`);
    const cutoff = endOfRange - gapThresholdHours * 3_600_000;
    const rangeStart = from ? toMillis(`${from}T00:00:00`) : null;

    const current = stores
        .map((s) => ({ store: s, last: s.periods[s.periods.length - 1] }))
        .filter(({ last }) => last && toMillis(last.lastSeen) >= cutoff)
        .map(({ store, last }) => ({ value: Number(last.value), storeName: store.storeName }));
    const lowestNow = current.reduce((best, c) => (best == null || c.value < best.value ? c : best), null);

    // Precio de cada tienda al inicio del rango (o su primer precio si empezó a reportar después)
    const startValues = stores
        .map((s) => {
            if (!s.periods.length) return null;
            const t = rangeStart ?? toMillis(s.periods[0].from);
            return valueAt(s.periods, t) ?? Number(s.periods[0].value);
        })
        .filter((v) => v != null);
    const startMin = startValues.length ? Math.min(...startValues) : null;
    const change = lowestNow && startMin ? { from: startMin, to: lowestNow.value, ratio: (lowestNow.value - startMin) / startMin } : null;

    let rangeMin = null;
    let rangeMax = null;
    for (const s of stores) {
        for (const p of s.periods) {
            const value = Number(p.value);
            const date = p.from < (from ?? '') ? `${from}T00:00:00` : p.from;
            if (!rangeMin || value < rangeMin.value) rangeMin = { value, storeName: s.storeName, date };
            if (!rangeMax || value > rangeMax.value) rangeMax = { value, storeName: s.storeName, date };
        }
    }

    return { lowestNow, storesNow: current.length, storesTotal: stores.length, change, rangeMin, rangeMax };
}
