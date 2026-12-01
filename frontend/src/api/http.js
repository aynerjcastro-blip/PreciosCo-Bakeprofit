/*
 * Cliente HTTP compartido: un solo lugar para la URL base y el manejo de errores.
 * Así products.js, landing.js y los que vengan no repiten el mismo try/catch.
 */

// Vite lee VITE_API_URL del archivo .env; sin él usamos el backend local.
export const API_ORIGIN = import.meta.env.VITE_API_URL ?? 'http://localhost:8080';

export function responseError(response, body, fallbackMessage, reportLimits = false) {
    const error = new Error(body?.message ?? body?.error ?? fallbackMessage);
    error.status = response.status;
    error.code = body?.code;
    error.quotaType = body?.quotaType;
    error.retryAfter = response.headers.get('Retry-After');
    if (reportLimits) {
        window.dispatchEvent(new CustomEvent('plan-request-error', { detail: error }));
    }
    return error;
}

export function trimAiMessage(text) {
    return text.replace(/^\p{White_Space}+|\p{White_Space}+$/gu, '');
}

/**
 * GET que devuelve el JSON o lanza un Error con `status` (0 si no hubo conexión).
 * @param {string} url URL completa
 * @param {{signal?: AbortSignal, cache?: RequestCache, headers?: HeadersInit, fallbackMessage?: string}} options
 */
export async function getJson(url, { signal, cache, headers, fallbackMessage = 'Error en la petición' } = {}) {
    let response;
    try {
        response = await fetch(url, { signal, cache, headers });
    } catch (error) {
        if (error.name === 'AbortError') throw error;
        const connectionError = new Error('No se pudo conectar con el servidor');
        connectionError.status = 0;
        throw connectionError;
    }

    if (!response.ok) {
        const body = await response.json().catch(() => null);
        throw responseError(response, body, fallbackMessage);
    }
    return response.json();
}
