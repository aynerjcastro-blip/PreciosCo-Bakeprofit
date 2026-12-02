/*
 * Rangos rápidos de precio por sección. Son un atajo para llenar mínimo y máximo, no otra regla:
 * los límites son inclusivos, así que un precio igual a un corte entra en los dos rangos vecinos.
 * Cada sección tiene su escala: un repuesto de $350.000 caería siempre en "Más de $30.000" con los
 * cortes de supermercado. min o max vacío = sin ese límite (mismas cadenas que viajan en la URL).
 */

const formatCop = (value) => `$${Number(value).toLocaleString('es-CO')}`;

/** Tres rangos: hasta `low`, de `low` a `high` y más de `high`. */
function presets(low, high) {
    return [
        { id: `hasta-${low}`, label: `Hasta ${formatCop(low)}`, min: '', max: String(low) },
        { id: `${low}-a-${high}`, label: `${formatCop(low)} a ${formatCop(high)}`, min: String(low), max: String(high) },
        { id: `mas-de-${high}`, label: `Más de ${formatCop(high)}`, min: String(high), max: '' },
    ];
}

const DEFAULT_PRESETS = presets(10000, 30000);

const PRESETS_BY_SECTOR = {
    supermercados: DEFAULT_PRESETS,
    droguerias: DEFAULT_PRESETS,
    'cuidado-facial': presets(30000, 80000),
    repuestos: presets(50000, 200000),
};

/** Rangos de la sección (slug de ?sector=); sin sección, los de supermercado. */
export function pricePresetsFor(sectorSlug) {
    return PRESETS_BY_SECTOR[sectorSlug] ?? DEFAULT_PRESETS;
}
