import { API_ORIGIN, responseError } from './http';
import { invalidateAccountPlan } from './accountPlan';
import { getToken } from '../utils/auth-helper';

/**
 * Envía un mensaje al chat de IA con streaming SSE.
 * Llama al callback `onChunk` por cada fragmento de texto que llega.
 *
 * @param {{ section: string, message: string, history: Array }} payload
 * @param {(text: string) => void} onChunk — callback por cada fragmento
 * @returns {Promise<{ queriesUsed: number, queriesLimit: number, plan: string }>}
 *          Resuelve con la info de cuota cuando el stream termina.
 */
export function streamAiMessage(payload, onChunk) {
    return streamAi('/api/ai/chat/stream', payload, onChunk);
}

/**
 * Pide una receta con ingredientes vinculados al catálogo (SCRUM-325).
 *
 * @param {{ message: string, history: Array }} payload — message: el plato
 * @param {(text: string) => void} onChunk — callback por cada fragmento
 * @returns {Promise<{ recipesUsed: number, recipesLimit: number, plan: string,
 *          dish: string, servings: number, estimatedTotal: number,
 *          ingredients: Array<{ name: string, quantity: string, available: boolean,
 *          productName?: string, storeName?: string, price?: number, url?: string }> }>}
 */
export function streamAiRecipe(payload, onChunk) {
    return streamAi('/api/ai/supermercados/receta', payload, onChunk);
}

/**
 * Recomendaciones de cuidado facial por tipo de piel, necesidades y presupuesto (HU-40).
 *
 * @param {{ message: string, history: Array }} payload — texto libre del usuario
 * @param {(text: string) => void} onChunk — callback por cada fragmento
 * @returns {Promise<{ queriesUsed: number, queriesLimit: number, plan: string, disclaimer: string,
 *          skinType: string|null, needs: string[], budget: number|null,
 *          groups: Array<{ type: string, label: string,
 *            withinBudget: Array<{ name: string, brand?: string, store: string, price: number, url?: string }>,
 *            cheapestOverBudget: object|null }> }>}
 */
export function streamAiFacial(payload, onChunk) {
    return streamAi('/api/ai/cuidado-facial', payload, onChunk);
}

/**
 * Asistente de repuestos para automóviles: pieza + vehículo, o referencia del fabricante.
 *
 * @param {{ message: string, history: Array }} payload — texto libre del usuario
 * @param {(text: string) => void} onChunk — callback por cada fragmento
 * @returns {Promise<{ queriesUsed: number, queriesLimit: number, plan: string, disclaimer: string,
 *          part: string|null, vehicle: string|null, reference: string|null,
 *          options: Array<{ productId: number, name: string, brand?: string, reference?: string,
 *            referenceMatch: boolean, vehicleMatch: boolean,
 *            offers: Array<{ store: string, price: number, url?: string }> }> }>}
 */
export function streamAiParts(payload, onChunk) {
    return streamAi('/api/ai/repuestos', payload, onChunk);
}

/** Cliente SSE común: errores HTTP (400/429/503) llegan como JSON antes del stream. */
function streamAi(path, payload, onChunk) {
    return requestAiStream(path, payload, onChunk).finally(invalidateAccountPlan);
}

async function requestAiStream(path, payload, onChunk) {
    const res = await fetch(`${API_ORIGIN}${path}`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            Authorization: `Bearer ${getToken()}`,
            // application/json: los errores 400/429 llegan como JSON antes del stream
            Accept: 'text/event-stream, application/json',
        },
        body: JSON.stringify(payload),
    });

    if (!res.ok) {
        const body = await res.json().catch(() => null);
        throw responseError(res, body, 'Error en el chat de IA', true);
    }

    // Leer el stream SSE como texto
    const reader = res.body.getReader();
    const decoder = new TextDecoder();
    let quotaInfo = null;
    let buffer = '';
    // Fuera del bucle: "event:" y "data:" pueden llegar en lecturas distintas
    let currentEvent = null;

    while (true) {
        const { done, value } = await reader.read();
        if (done) break;

        buffer += decoder.decode(value, { stream: true });

        // Procesar líneas completas del buffer
        const lines = buffer.split('\n');
        // Guardar la última línea incompleta para la siguiente iteración
        buffer = lines.pop() || '';

        for (const rawLine of lines) {
            const line = rawLine.replace(/\r$/, '');

            if (line === '') {
                currentEvent = null; // línea vacía = fin del evento SSE
            } else if (line.startsWith('event:')) {
                currentEvent = line.slice('event:'.length).trim();
            } else if (line.startsWith('data:')) {
                const data = line.slice('data:'.length).trim();
                if (!data) continue;

                let parsed;
                try {
                    parsed = JSON.parse(data);
                } catch {
                    continue; // fragmento no JSON: se ignora
                }

                if (currentEvent === 'chunk' && parsed.text) {
                    onChunk(parsed.text);
                } else if (currentEvent === 'done') {
                    quotaInfo = parsed;
                } else if (currentEvent === 'error') {
                    // Fuera del try/catch del JSON: el error SIEMPRE llega a la UI
                    reader.cancel().catch(() => {});
                    throw new Error(parsed.message || 'Error en el chat de IA');
                }
            }
        }
    }

    return quotaInfo || {};
}

/**
 * Envía un mensaje al chat de IA (sin streaming — fallback).
 * @param {{ section: string, message: string, history: Array }} payload
 * @returns {Promise<{ reply: string, queriesUsed: number, queriesLimit: number, plan: string }>}
 */
export function sendAiMessage(payload) {
    return requestAiMessage(payload).finally(invalidateAccountPlan);
}

async function requestAiMessage(payload) {
    const res = await fetch(`${API_ORIGIN}/api/ai/chat`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            Authorization: `Bearer ${getToken()}`,
        },
        body: JSON.stringify(payload),
    });

    if (!res.ok) {
        const body = await res.json().catch(() => null);
        throw responseError(res, body, 'Error en el chat de IA', true);
    }
    return res.json();
}

/**
 * Consulta la cuota actual del usuario para consultas IA.
 * @returns {Promise<{ queriesUsed: number, queriesLimit: number, plan: string }>}
 */
export async function fetchAiQuota() {
    const res = await fetch(`${API_ORIGIN}/api/ai/quota`, {
        headers: { Authorization: `Bearer ${getToken()}` },
    });

    if (!res.ok) {
        const body = await res.json().catch(() => null);
        throw new Error(body?.message ?? 'No se pudo obtener la cuota');
    }
    return res.json();
}
