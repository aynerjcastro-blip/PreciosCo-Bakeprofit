import { getToken } from '@/utils/auth-helper';
import { API_ORIGIN } from './http';

/*
 * Cliente de la administración (HU-44, HU-45, HU-46 y HT-26): /api/admin/users, /api/admin/metrics y
 * /api/admin/catalog. Todas las peticiones llevan el JWT de la sesión; el backend exige el rol ADMIN.
 */
const ADMIN_USERS = `${API_ORIGIN}/api/admin/users`;
const ADMIN_METRICS = `${API_ORIGIN}/api/admin/metrics`;
const ADMIN_CATALOG = `${API_ORIGIN}/api/admin/catalog`;

// El backend no entrega más de 50 filas por página; las listas de opciones piden páginas hasta agotarlas
const OPTIONS_PAGE_SIZE = 50;
const OPTIONS_MAX_PAGES = 20;

/**
 * Petición al backend con el JWT de la sesión.
 * Lanza un Error con el mensaje del backend y `status` con el código HTTP
 * (0 cuando no hubo conexión), para que cada pantalla decida qué mostrar.
 *
 * @param {string} path - ruta relativa a `base` ('' para la lista de clientes, '/5' para un cliente)
 * @param {{method?: string, body?: object, params?: object, signal?: AbortSignal, base?: string}} [options]
 *   `base` es la URL a la que se le agrega `path`; por defecto /api/admin/users
 * @returns {Promise<object|null>} cuerpo JSON de la respuesta, o null si fue 204
 */
async function request(path = '', { method = 'GET', body, params, signal, base = ADMIN_USERS } = {}) {
    const headers = {};
    if (body) headers['Content-Type'] = 'application/json';
    const token = getToken();
    if (token) headers.Authorization = `Bearer ${token}`;

    // Los parámetros vacíos no se envían: el backend los trata como «sin filtro»
    const query = new URLSearchParams();
    Object.entries(params ?? {}).forEach(([key, value]) => {
        if (value !== undefined && value !== null && value !== '') query.set(key, value);
    });
    const queryString = query.toString();
    const url = `${base}${path}${queryString ? `?${queryString}` : ''}`;

    let response;
    try {
        response = await fetch(url, {
            method,
            headers,
            body: body ? JSON.stringify(body) : undefined,
            signal,
        });
    } catch (error) {
        if (error.name === 'AbortError') throw error;
        const connectionError = new Error('No se pudo conectar con el servidor. Intenta de nuevo en unos minutos.');
        connectionError.status = 0;
        throw connectionError;
    }

    // 204: la acción salió bien y no hay cuerpo (activar, desactivar y eliminar)
    if (response.status === 204) return null;

    let data = null;
    try {
        data = await response.json();
    } catch {
        // Respuesta sin cuerpo JSON: se usa el mensaje genérico
    }

    if (!response.ok) {
        const error = new Error(data?.message || 'No se pudo completar la acción.');
        error.status = response.status;
        throw error;
    }
    return data;
}

/**
 * Lista y filtra clientes, de los más recientes a los más antiguos.
 *
 * @param {{q?: string, active?: string, plan?: string, page?: number, size?: number}} [filters]
 *   `active` es 'true' o 'false' (vacío = todos); `plan` es 'FREE' o 'PREMIUM'
 * @param {AbortSignal} [signal]
 * @returns {Promise<{content: object[], page: {number: number, size: number, totalElements: number, totalPages: number}}>}
 */
export function listUsers({ q, active, plan, page = 0, size = 20 } = {}, signal) {
    return request('', { params: { q, active, plan, page, size }, signal });
}

/** Crea un cliente. Devuelve { user, emailSent }: emailSent es false si el correo con el enlace no salió. */
export function createUser({ name, email }) {
    return request('', { method: 'POST', body: { name, email } });
}

/** Edita nombre y correo de un cliente. Devuelve el cliente actualizado. */
export function updateUser(id, { name, email }) {
    return request(`/${id}`, { method: 'PUT', body: { name, email } });
}

/** Elimina (anonimiza) la cuenta de un cliente. Es irreversible. */
export function deleteUser(id) {
    return request(`/${id}`, { method: 'DELETE' });
}

export function activateUser(id) {
    return request(`/${id}/activate`, { method: 'PATCH' });
}

export function deactivateUser(id) {
    return request(`/${id}/deactivate`, { method: 'PATCH' });
}

/** Historial de acciones de administradores sobre una cuenta, de la más reciente a la más antigua. */
export function getUserHistory(id, { page = 0, size = 20 } = {}, signal) {
    return request(`/${id}/history`, { params: { page, size }, signal });
}

/**
 * Métricas de clientes activos (HU-45): clientes en línea ahora y activos por periodo con sus promedios.
 *
 * @param {'DAY'|'WEEK'|'MONTH'} [period] DAY = últimos 30 días, WEEK = últimas 12 semanas, MONTH = últimos 12 meses
 * @param {AbortSignal} [signal]
 * @returns {Promise<{
 *   period: string, from: string, to: string, generatedAt: string, onlineNow: number,
 *   averageDailyActive: number,
 *   points: {start: string, end: string, activeClients: number, dailyAverage: number}[]
 * }>}
 */
export function getClientMetrics(period = 'DAY', signal) {
    return request('/clients', { base: ADMIN_METRICS, params: { period }, signal });
}

/**
 * Rankings de productos (HU-46): los más seguidos (conteo vigente, sin periodo) y los más buscados
 * en un periodo. El periodo solo afecta a los más buscados.
 *
 * @param {'DAYS_7'|'DAYS_30'|'DAYS_90'} [period] ventana de búsquedas; hoy cuenta como el último día
 * @param {AbortSignal} [signal]
 * @returns {Promise<{
 *   generatedAt: string, period: string, from: string, to: string, limit: number,
 *   mostFollowed: {position: number, productId: number, name: string, brand: string|null,
 *                  category: string, count: number}[],
 *   mostSearched: {position: number, productId: number, name: string, brand: string|null,
 *                  category: string, count: number}[]
 * }>}
 */
export function getProductRankings(period = 'DAYS_30', signal) {
    return request('/rankings', { base: ADMIN_METRICS, params: { period }, signal });
}
const ADMIN_PRICES = `${API_ORIGIN}/api/admin/prices`;

/**
 * Historial de precios de un producto por tienda (HT-27, RF44, RF68).
 *
 * @param {number|string} productId
 * @param {number|null} [days] últimos N días incluido hoy; null = todo el historial
 * @param {AbortSignal} [signal]
 * @returns {Promise<{
 *   productId: number, productName: string, brand: string|null, unit: string|null, category: string|null,
 *   from: string|null, to: string, gapThresholdHours: number,
 *   stores: {storeId: number, storeName: string, active: boolean,
 *            periods: {priceId: number, value: number, from: string, lastSeen: string,
 *                      source: string|null, productUrl: string|null, continuesToNext: boolean}[]}[]
 * }>}
 */
export function getPriceHistory(productId, days = 90, signal) {
    return request(`/products/${productId}/history`, { base: ADMIN_PRICES, params: { days }, signal });
}

/**
 * Resumen de clientes para las tarjetas del panel (HU-44): total, activos, Premium y registros del
 * mes en curso y del anterior.
 *
 * @param {AbortSignal} [signal]
 * @returns {Promise<{total: number, active: number, premium: number, registeredThisMonth: number,
 *          registeredLastMonth: number, monthStart: string}>}
 */
export function getUserSummary(signal) {
    return request('/summary', { signal });
}

/*
 * Catálogo (HT-26, RF43 y RF67): un mismo cliente para las cuatro entidades. `entity` es el tramo de la
 * ruta del backend: 'products', 'stores', 'categories' o 'brands'.
 */

/**
 * Lista y filtra una entidad del catálogo, de la más reciente a la más antigua, con inactivos incluidos.
 *
 * @param {'products'|'stores'|'categories'|'brands'} entity
 * @param {{q?: string, active?: string, page?: number, size?: number, level?: string,
 *          sectionId?: string, categoryId?: string, brandId?: string}} [filters]
 *   `level` (categorías) es 'ROOT' o 'LEAF'; `sectionId` (tiendas); `categoryId` y `brandId` (productos)
 * @param {AbortSignal} [signal]
 * @returns {Promise<{content: object[], page: {number: number, size: number, totalElements: number, totalPages: number}}>}
 */
export function listCatalog(entity, { page = 0, size = 20, ...filters } = {}, signal) {
    return request(`/${entity}`, { base: ADMIN_CATALOG, params: { ...filters, page, size }, signal });
}

/** Todas las filas de una entidad, páginas incluidas: para llenar listas de opciones (secciones, marcas...). */
export async function listAllCatalog(entity, filters = {}, signal) {
    const items = [];
    for (let page = 0; page < OPTIONS_MAX_PAGES; page += 1) {
        const data = await listCatalog(entity, { ...filters, page, size: OPTIONS_PAGE_SIZE }, signal);
        items.push(...data.content);
        if (page + 1 >= data.page.totalPages) break;
    }
    return items;
}

/** Detalle de un registro: trae los conteos de sus relaciones y los avisos (HT-26, D6). */
export function getCatalogItem(entity, id, signal) {
    return request(`/${entity}/${id}`, { base: ADMIN_CATALOG, signal });
}

export function createCatalogItem(entity, body) {
    return request(`/${entity}`, { method: 'POST', body, base: ADMIN_CATALOG });
}

export function updateCatalogItem(entity, id, body) {
    return request(`/${entity}/${id}`, { method: 'PUT', body, base: ADMIN_CATALOG });
}

export function activateCatalogItem(entity, id) {
    return request(`/${entity}/${id}/activate`, { method: 'PATCH', base: ADMIN_CATALOG });
}

export function deactivateCatalogItem(entity, id) {
    return request(`/${entity}/${id}/deactivate`, { method: 'PATCH', base: ADMIN_CATALOG });
}

/** Borrado físico: solo si nada lo referencia; si no, el backend responde 409 diciendo qué y cuántas. */
export function deleteCatalogItem(entity, id) {
    return request(`/${entity}/${id}`, { method: 'DELETE', base: ADMIN_CATALOG });
}

/** Historial de cambios de un registro (RN-23), del más reciente al más antiguo; sirve también si ya no existe. */
export function getCatalogHistory(entity, id, { page = 0, size = 20 } = {}, signal) {
    return request(`/${entity}/${id}/history`, { base: ADMIN_CATALOG, params: { page, size }, signal });
}
