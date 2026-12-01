import styles from './Pagination.module.css';

const integer = new Intl.NumberFormat('es-CO');

/**
 * Números de página a mostrar alrededor de la actual, con «…» en los saltos.
 * Ej. (0-based) actual 5 de 49 -> [0, '…', 4, 5, 6, '…', 48].
 */
function pageWindow(current, total, radius = 1) {
    const pages = new Set([0, total - 1]);
    for (let p = current - radius; p <= current + radius; p++) {
        if (p >= 0 && p < total) pages.add(p);
    }
    const sorted = [...pages].filter((p) => p >= 0).sort((a, b) => a - b);
    const out = [];
    sorted.forEach((p, i) => {
        if (i > 0 && p - sorted[i - 1] > 1) out.push(p - sorted[i - 1] === 2 ? sorted[i - 1] + 1 : '…');
        out.push(p);
    });
    return out;
}

/**
 * Paginación del panel: «Mostrando 21–40 de 976», páginas numeradas con saltos, primera/última y
 * cuántas filas por página. Es una <nav> con aria-current en la página actual.
 *
 * @param {{ page: number, totalPages: number, totalElements: number, size: number,
 *           onPage: (p: number) => void, onSize?: (s: number) => void, sizes?: number[],
 *           noun: string, disabled?: boolean }} props `page` empieza en 0; `noun` en plural
 */
export default function Pagination({
    page, totalPages, totalElements, size, onPage, onSize, sizes = [20, 50], noun, disabled = false,
}) {
    if (!totalPages) return null;
    const first = page * size + 1;
    const last = Math.min((page + 1) * size, totalElements);
    const go = (p) => () => onPage(p);

    return (
        <div className={styles.bar}>
            <p className={styles.summary} aria-live="polite">
                Mostrando <strong>{integer.format(first)}–{integer.format(last)}</strong> de{' '}
                <strong>{integer.format(totalElements)}</strong> {noun}
            </p>

            <nav className={styles.pages} aria-label={`Páginas de ${noun}`}>
                <button type="button" className={styles.nav} onClick={go(0)} disabled={disabled || page === 0}
                    aria-label="Primera página">
                    «
                </button>
                <button type="button" className={styles.nav} onClick={go(page - 1)} disabled={disabled || page === 0}
                    aria-label="Página anterior">
                    ‹ <span className={styles.navText}>Anterior</span>
                </button>
                <ul className={styles.list}>
                    {pageWindow(page, totalPages).map((p, i) => (
                        <li key={`${p}-${i}`}>
                            {p === '…' ? (
                                <span className={styles.gap} aria-hidden="true">…</span>
                            ) : (
                                <button
                                    type="button"
                                    className={`${styles.page} ${p === page ? styles.current : ''}`}
                                    onClick={go(p)}
                                    disabled={disabled}
                                    aria-current={p === page ? 'page' : undefined}
                                    aria-label={`Página ${p + 1}`}
                                >
                                    {p + 1}
                                </button>
                            )}
                        </li>
                    ))}
                </ul>
                <button type="button" className={styles.nav} onClick={go(page + 1)}
                    disabled={disabled || page + 1 >= totalPages} aria-label="Página siguiente">
                    <span className={styles.navText}>Siguiente</span> ›
                </button>
                <button type="button" className={styles.nav} onClick={go(totalPages - 1)}
                    disabled={disabled || page + 1 >= totalPages} aria-label="Última página">
                    »
                </button>
            </nav>

            {onSize && (
                <label className={styles.size}>
                    <span>Por página</span>
                    <select value={size} onChange={(e) => onSize(Number(e.target.value))} disabled={disabled}>
                        {sizes.map((s) => <option key={s} value={s}>{s}</option>)}
                    </select>
                </label>
            )}
        </div>
    );
}
