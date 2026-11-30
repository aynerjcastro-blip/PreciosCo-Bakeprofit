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
    return getPlanData('/plan', signal);
}

export function getFreePlanLimits(signal) {
    return getPlanData('/plan/free-limits', signal);
}

function getPlanData(path, signal) {
    const token = getToken();
    return getJson(`${API_ORIGIN}/api/account${path}`, {
        signal,
        cache: 'no-store',
        headers: token ? { Authorization: `Bearer ${token}` } : undefined,
        fallbackMessage: 'No pudimos cargar tu plan.',
    });
}
