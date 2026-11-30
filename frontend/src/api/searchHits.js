/*
 * Anota las búsquedas por producto (HU-46, RF66, decisión D1): cuando un cliente abre un producto
 * desde los resultados de Search, se le avisa al backend para el ranking de «más buscados».
 *
 * - Privacidad (D4): solo viaja el id del producto. No lleva el token de sesión, cuerpo ni texto buscado.
 * - Es un aviso en segundo plano: nunca espera respuesta, nunca lanza errores y nunca debe retrasar ni
 *   romper la navegación al comparador. Si falla, simplemente no se anota esa búsqueda.
 */

import { API_ORIGIN } from './http';

const API_BASE = `${API_ORIGIN}/api/metrics/search-hits`;

/**
 * Anota que el cliente abrió `productId` desde los resultados de una búsqueda.
 *
 * @param {number} productId id del producto abierto
 */
export function recordSearchHit(productId) {
    if (!Number.isInteger(productId) || productId <= 0) return;

    try {
        // keepalive: la petición sigue aunque la página cambie al comparador justo después del clic
        fetch(`${API_BASE}/${productId}`, { method: 'POST', keepalive: true }).catch(() => {});
    } catch {
        // Un fallo al anotar la búsqueda no debe afectar al cliente
    }
}