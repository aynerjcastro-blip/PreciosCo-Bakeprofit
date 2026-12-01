import { listUsers } from '@/api/admin';

/** Tamaño máximo de página que acepta el backend (AdminUserService.MAX_PAGE_SIZE). */
const PAGE_SIZE = 50;
/** Tope de seguridad: no exporta más de 200 páginas (10.000 clientes). */
const MAX_PAGES = 200;

const PLAN_LABEL = { FREE: 'Gratuito', PREMIUM: 'Premium' };
const PROVIDER_LABEL = { LOCAL: 'Correo y contraseña', GOOGLE: 'Google' };

/** Escapa un valor para CSV: comillas dobles y, si hace falta, entre comillas. */
function cell(value) {
    const text = value == null ? '' : String(value);
    // Evita que Excel interprete fórmulas en datos escritos por usuarios (=, +, -, @)
    const safe = /^[=+\-@]/.test(text) ? `'${text}` : text;
    return /[";\n\r]/.test(safe) ? `"${safe.replace(/"/g, '""')}"` : safe;
}

/**
 * Descarga en CSV los clientes que cumplen los filtros actuales (todas las páginas).
 * Separador ";" y BOM UTF-8: Excel en español lo abre con tildes y columnas correctas.
 *
 * @param {{q?: string, active?: string, plan?: string}} filters los mismos del listado
 * @returns {Promise<number>} cuántos clientes se exportaron
 */
export async function exportUsersCsv(filters) {
    const rows = [];
    for (let page = 0; page < MAX_PAGES; page++) {
        const data = await listUsers({ ...filters, page, size: PAGE_SIZE });
        rows.push(...(data.content ?? []));
        if (page + 1 >= (data.page?.totalPages ?? 0)) break;
    }

    const header = ['ID', 'Nombre', 'Correo', 'Plan', 'Estado', 'Acceso', 'Fecha de registro'];
    const lines = rows.map((u) => [
        u.id,
        u.name,
        u.email,
        PLAN_LABEL[u.plan] ?? u.plan,
        u.active ? 'Activo' : 'Inactivo',
        PROVIDER_LABEL[u.authProvider] ?? u.authProvider ?? '',
        u.registrationDate ? u.registrationDate.slice(0, 10) : '',
    ].map(cell).join(';'));

    const BOM = String.fromCharCode(0xfeff);
    const csv = `${BOM}${[header.join(';'), ...lines].join('\r\n')}`;
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `clientes-preciosco-${new Date().toISOString().slice(0, 10)}.csv`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    return rows.length;
}
