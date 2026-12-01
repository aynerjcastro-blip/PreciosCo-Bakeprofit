/*
 * Nombre de tienda → logo en /public/assets/stores/. Única fuente para todo el sitio
 * (StoreLogo, presentación de sección, panel de administración).
 *
 * La tienda se reconoce por un FRAGMENTO de su nombre normalizado: sin tildes, en minúsculas
 * y sin espacios ni signos. Así "Éxito", "EXITO" y "Almacenes Éxito" llegan al mismo archivo,
 * y "Zona Repuestera" o "Zona-Repuestera S.A.S." también.
 * Si una tienda no tiene logo, el componente muestra sus iniciales.
 *
 * Para agregar un logo nuevo:
 *  1. Pon el .png en frontend/public/assets/stores/
 *  2. Agrega aquí un fragmento normalizado de su nombre (sin espacios) y la ruta
 */
const STORE_LOGOS = [
    { match: 'd1', src: '/assets/stores/d1.png' },
    { match: 'exito', src: '/assets/stores/exito.png' },
    { match: 'jumbo', src: '/assets/stores/jumbo.png' },
    { match: 'olimpica', src: '/assets/stores/olimpica.png' },
    { match: 'rebaja', src: '/assets/stores/larebaja.png' },
    { match: 'farmatodo', src: '/assets/stores/farmatodo.png' },
    { match: 'farmanorte', src: '/assets/stores/farmanorte.png' },
    { match: 'medipiel', src: '/assets/stores/medipiel.png' },
    { match: 'cutis', src: '/assets/stores/cutis.png' },
    { match: 'bellapiel', src: '/assets/stores/bellapiel.png' },
    { match: 'autoplanet', src: '/assets/stores/autoplanet.png' },
    { match: 'importadora', src: '/assets/stores/importadora.png' },
    { match: 'repuestera', src: '/assets/stores/zonarepuestera.png' },
];

/** Sin tildes, en minúsculas y solo letras y números. */
function normalize(name) {
    return String(name ?? '')
        .normalize('NFD')
        .replace(/[̀-ͯ]/g, '')
        .toLowerCase()
        .replace(/[^a-z0-9]/g, '');
}

/**
 * Ruta del logo de la tienda, o null si no tiene.
 * @param {string} storeName — nombre tal como viene del backend ("D1", "Éxito", etc.)
 * @returns {string|null}
 */
export function getStoreLogo(storeName) {
    const key = normalize(storeName);
    if (!key) return null;
    return STORE_LOGOS.find((logo) => key.includes(logo.match))?.src ?? null;
}
