/* Logos de marca y normalización compartidos por CatalogVisuals y QuickFilters. */

export function normalize(text) {
    return (text ?? '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
}

/** Logos de marca disponibles en public/assets/images/brands. */
const BRAND_LOGOS = [
    { match: 'loreal', src: '/assets/images/brands/loreal.png' },
    { match: "l'oreal", src: '/assets/images/brands/loreal.png' },
    { match: 'nivea', src: '/assets/images/brands/nivea.png' },
    { match: 'ponds', src: '/assets/images/brands/ponds.png' },
    { match: "pond's", src: '/assets/images/brands/ponds.png' },
    { match: 'bosch', src: '/assets/images/brands/bosch.png' },
    { match: 'michelin', src: '/assets/images/brands/michelin.svg' },
    { match: 'castrol', src: '/assets/images/brands/castrol.svg' },
];

/** Logo propio de la marca, si lo hay. */
export function brandLogo(name) {
    const key = normalize(name).replace(/\s+/g, ' ').trim();
    return BRAND_LOGOS.find((logo) => key === logo.match || key.startsWith(`${logo.match} `))?.src ?? null;
}

