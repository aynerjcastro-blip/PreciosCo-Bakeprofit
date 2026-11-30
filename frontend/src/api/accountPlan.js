import { API_ORIGIN, getJson } from './http';
import { getToken } from '../utils/auth-helper';

const refreshListeners = new Set();

export function invalidateAccountPlan() {
    if (refreshListeners.size) {
        refreshListeners.forEach(refresh => refresh());
        return;
    }

    if (getToken()) void getAccountPlan().catch(() => {});
}

export function subscribeToAccountPlanChanges(listener) {
    refreshListeners.add(listener);
    return () => refreshListeners.delete(listener);
}

export function getAccountPlan(signal) {
    const token = getToken();
    return getJson(`${API_ORIGIN}/api/account/plan`, {
        signal,
        cache: 'no-store',
        headers: token ? { Authorization: `Bearer ${token}` } : undefined,
        fallbackMessage: 'No pudimos cargar tu plan.',
    });
}
