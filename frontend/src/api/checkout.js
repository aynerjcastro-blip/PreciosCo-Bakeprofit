import { API_ORIGIN } from './http';
import { getToken } from '../utils/auth-helper';

export async function startCheckout() {
    const response = await fetch(`${API_ORIGIN}/api/subscriptions/checkout`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${getToken()}` },
    });
    if (!response.ok) {
        const error = await response.json().catch(() => null);
        throw new Error(error?.message || 'No pudimos iniciar el pago. Intenta nuevamente.');
    }
    const { checkoutUrl } = await response.json();
    const destination = new URL(checkoutUrl);
    if (destination.protocol !== 'https:') throw new Error('El enlace de pago no es válido.');
    window.location.assign(destination.href);
}
