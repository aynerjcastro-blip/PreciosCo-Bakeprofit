/*
 * Miniaturas de las fotos de producto.
 *
 * La mayoría de las tiendas publican sus fotos en VTEX (olimpica.vteximg.com.br,
 * medipielsa.vteximg.com.br, …), que entrega la misma foto redimensionada si la URL lleva el
 * tamaño junto al id: /arquivos/ids/2396299/foto.jpg → /arquivos/ids/2396299-300-300/foto.jpg.
 * Una tarjeta de 140 px no necesita la foto original de 1000 px: la miniatura pesa unas 7 veces
 * menos (7 KB frente a 55 KB medidos) y la página carga mucho más rápido.
 *
 * Las URLs de otros servidores se devuelven tal cual. ProductImage vuelve a la original si la
 * miniatura no carga.
 */

const VTEX_HOST = /(^|\.)(vteximg\.com\.br|vtexassets\.com)$/i;
const VTEX_IMAGE_ID = /\/arquivos\/ids\/(\d+)(?:-\d+-\d+)?\//;

/**
 * @param {string|null|undefined} src URL de la foto que publica la tienda
 * @param {number} size lado en píxeles de la miniatura (ancho y alto máximos)
 * @returns {string|null|undefined} la URL de la miniatura, o `src` si no se puede redimensionar
 */
export function thumbnailUrl(src, size) {
    if (!src || !size) return src;
    let url;
    try {
        url = new URL(src);
    } catch {
        return src;
    }
    if (!VTEX_HOST.test(url.hostname) || !VTEX_IMAGE_ID.test(url.pathname)) return src;
    const px = Math.round(size);
    url.pathname = url.pathname.replace(VTEX_IMAGE_ID, `/arquivos/ids/$1-${px}-${px}/`);
    return url.toString();
}
