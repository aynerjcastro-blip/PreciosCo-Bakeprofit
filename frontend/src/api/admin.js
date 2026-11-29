import { getToken } from '@/utils/auth-helper';
import { API_ORIGIN } from './http';

/*
 * Cliente de la administración de clientes (HU-44): /api/admin/users.
 * Todas las peticiones llevan el JWT de la sesión; el backend exige el rol ADMIN.
 */
const ADMIN_USERS = `${API_ORIGIN}/api/admin/users`;

/**
 * Petición al backend con el JWT de la sesión.
 * Lanza un Error con el mensaje del backend y `status` con el código HTTP
 * (0 cuando no hubo conexión), para que cada pantalla decida qué mostrar.
 *
 * @param {string} path - ruta relativa a /api/admin/users ('' para la lista, '/5' para un cliente)
 * @param {{method?: string, body?: object, params?: object, signal?: AbortSignal}} [options]
 * @returns {Promise<object|null>} cuerpo JSON de la respuesta, o null si fue 204
 */
async function request(path = '', { method = 'GET', body, params, signal } = {}) {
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
    const url = `${ADMIN_USERS}${path}${queryString ? `?${queryString}` : ''}`;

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