import { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import PriceHistoryChart from '@/components/admin/PriceHistoryChart';
import { tableRows, seriesColor } from '@/components/admin/priceHistorySeries';
import adminStyles from '@/components/admin/Admin.module.css';
import styles from '@/components/admin/AdminPriceHistory.module.css';
import { getPriceHistory } from '@/api/admin';
import { searchProducts } from '@/api/products';

/** Conjunto vacío estable (para no crear uno nuevo en cada render). */
const EMPTY = new Set();

const RANGES = [
    { value: 30, label: '30 días' },
    { value: 90, label: '90 días' },
    { value: null, label: 'Todo' },
];

const COP = new Intl.NumberFormat('es-CO', { style: 'currency', currency: 'COP', maximumFractionDigits: 0 });
const DATE_TIME = new Intl.DateTimeFormat('es-CO', {
    day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit',
});
const DAY = new Intl.DateTimeFormat('es-CO', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' });

function errorMessage(error) {
    if (error.status === 401) return 'Tu sesión expiró. Inicia sesión de nuevo.';
    if (error.status === 403) return 'No tienes permiso para ver el historial de precios.';
    if (error.status === 404) return 'El producto no existe.';
    return error.message;
}

/** Buscador de productos con sugerencias (usa la búsqueda pública del catálogo). */
function ProductPicker({ onPick }) {
    const [query, setQuery] = useState('');
    // Resultado de la última búsqueda, con el texto que la produjo
    const [found, setFound] = useState({ text: '', results: [], failure: null });

    const text = query.trim();
    const active = text.length >= 2;
    const loading = active && found.text !== text;
    const results = active && found.text === text ? found.results : [];
    const failure = active && found.text === text ? found.failure : null;

    useEffect(() => {
        if (text.length < 2) return undefined;
        const controller = new AbortController();
        const timer = setTimeout(async () => {
            try {
                const page = await searchProducts({ name: text, size: 8 }, { signal: controller.signal });
                setFound({ text, results: page.content ?? [], failure: null });
            } catch (error) {
                if (error.name !== 'AbortError') setFound({ text, results: [], failure: error.message });
            }
        }, 300);
        return () => {
            clearTimeout(timer);
            controller.abort();
        };
    }, [text]);

    return (
        <div className={styles.picker}>
            <label className={styles.label} htmlFor="price-history-search">Producto</label>
            <input
                id="price-history-search"
                className={adminStyles.control}
                type="search"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Busca por nombre, p. ej. «arroz diana»"
                autoComplete="off"
            />
            {loading && <p className={styles.hint}>Buscando...</p>}
            {failure && <p className={styles.hint} role="alert">{failure}</p>}
            {results.length > 0 && (
                <ul className={styles.results}>
                    {results.map((product) => (
                        <li key={product.id}>
                            <button
                                type="button"
                                className={styles.result}
                                onClick={() => {
                                    onPick(product.id);
                                    setQuery('');
                                }}
                            >
                                <span className={styles.resultName}>{product.name}</span>
                                <span className={styles.resultMeta}>
                                    {[product.brand, product.category, product.unit].filter(Boolean).join(' · ')}
                                </span>
                            </button>
                        </li>
                    ))}
                </ul>
            )}
            {!loading && active && results.length === 0 && !failure && (
                <p className={styles.hint}>No se encontraron productos activos con ese nombre.</p>
            )}
        </div>
    );
}

/**
 * Historial de precios para el administrador (HT-27, RF44, RF68): una serie por tienda con sus fechas
 * y, debajo, la tabla de periodos registrados con su fuente. El producto elegido queda en la URL
 * (?producto=ID) para poder compartir el enlace.
 */
export default function AdminPriceHistory() {
    const [params, setParams] = useSearchParams();
    const productId = params.get('producto');
    const [days, setDays] = useState(90);
    // Respuesta de la última petición, con la clave (producto|rango) que la produjo
    const [result, setResult] = useState({ key: null, data: null, error: null });
    // Tiendas ocultas con la leyenda; se reinician al cambiar de producto
    const [hiddenState, setHiddenState] = useState({ productId: null, ids: new Set() });

    const requestKey = productId ? `${productId}|${days}` : null;
    const current = result.key === requestKey;
    const loading = Boolean(requestKey) && !current;
    // Mientras carga otro rango del mismo producto se sigue mostrando el anterior
    const data = result.data && String(result.data.productId) === String(productId) ? result.data : null;
    const error = current ? result.error : null;
    const hidden = hiddenState.productId === productId ? hiddenState.ids : EMPTY;

    useEffect(() => {
        if (!requestKey) return undefined;
        const controller = new AbortController();
        getPriceHistory(productId, days, controller.signal)
            .then((response) => setResult({ key: requestKey, data: response, error: null }))
            .catch((e) => {
                if (e.name !== 'AbortError') setResult((prev) => ({ key: requestKey, data: prev.data, error: e }));
            });
        return () => controller.abort();
    }, [requestKey, productId, days]);

    const stores = useMemo(() => data?.stores ?? [], [data]);
    const colorIndex = useMemo(() => new Map(stores.map((s, i) => [s.storeId, i])), [stores]);
    const rows = useMemo(
        () => tableRows(stores).filter((row) => !hidden.has(row.storeId)),
        [stores, hidden],
    );
    const rangeStart = data?.from ? new Date(`${data.from}T00:00:00`).getTime() : null;
    const loaded = data && String(data.productId) === String(productId);

    function toggle(storeId) {
        const next = new Set(hidden);
        if (next.has(storeId)) next.delete(storeId); else next.add(storeId);
        setHiddenState({ productId, ids: next });
    }

    return (
        <div className={adminStyles.page}>
            <header className={adminStyles.header}>
                <div>
                    <h1 className={adminStyles.title}>Historial de precios</h1>
                    <p className={adminStyles.subtitle}>
                        Cómo ha cambiado el precio de un producto en cada tienda, con la fecha y la fuente de
                        cada registro.
                    </p>
                </div>
            </header>

            <ProductPicker onPick={(id) => setParams({ producto: String(id) })} />

            {!productId && (
                <p className={styles.empty}>Busca un producto para ver su historial de precios.</p>
            )}

            {error && (
                <div className={`${adminStyles.notice} ${adminStyles.noticeError}`} role="alert">
                    <span>{errorMessage(error)}</span>
                </div>
            )}

            {productId && loaded && (
                <section className={adminStyles.card} aria-labelledby="ph-product">
                    <div className={styles.cardHeader}>
                        <div>
                            <h2 id="ph-product" className={styles.product}>{data.productName}</h2>
                            <p className={styles.productMeta}>
                                {[data.brand, data.category, data.unit].filter(Boolean).join(' · ')}
                            </p>
                        </div>
                        <div className={styles.ranges} role="group" aria-label="Rango de fechas">
                            {RANGES.map((range) => (
                                <button
                                    key={range.label}
                                    type="button"
                                    className={`${styles.range} ${range.value === days ? styles.rangeActive : ''}`}
                                    aria-pressed={range.value === days}
                                    onClick={() => setDays(range.value)}
                                    disabled={loading}
                                >
                                    {range.label}
                                </button>
                            ))}
                        </div>
                    </div>

                    {stores.length === 0 ? (
                        <p className={styles.empty} role="status">
                            {data.from
                                ? `No hay precios registrados de este producto desde el ${DAY.format(new Date(`${data.from}T00:00:00Z`))}.`
                                : 'No hay precios registrados de este producto.'}
                        </p>
                    ) : (
                        <>
                            <PriceHistoryChart stores={stores} rangeStart={rangeStart} hidden={hidden} onToggle={toggle} />
                            <p className={styles.note}>
                                La línea se corta cuando una tienda pasó más de {Math.round(data.gapThresholdHours / 24)} días
                                sin que se confirmara su precio. Haz clic en una tienda para ocultarla o mostrarla.
                            </p>

                            <h3 className={styles.tableTitle}>Precios registrados</h3>
                            <div className={`${adminStyles.tableWrap} viz-series`}>
                                <table className={adminStyles.table}>
                                    <thead>
                                        <tr>
                                            <th scope="col">Tienda</th>
                                            <th scope="col" className={styles.num}>Precio</th>
                                            <th scope="col">Vigente desde</th>
                                            <th scope="col">Visto por última vez</th>
                                            <th scope="col">Fuente</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        {rows.map((row) => (
                                            <tr key={row.priceId}>
                                                <td>
                                                    <span className={styles.storeCell}>
                                                        <span
                                                            className={styles.swatch}
                                                            style={{ background: seriesColor(colorIndex.get(row.storeId)) }}
                                                            aria-hidden="true"
                                                        />
                                                        {row.productUrl ? (
                                                            <a href={row.productUrl} target="_blank" rel="noopener noreferrer">
                                                                {row.storeName}
                                                            </a>
                                                        ) : row.storeName}
                                                    </span>
                                                </td>
                                                <td className={styles.num}>{COP.format(Number(row.value))}</td>
                                                <td>{DATE_TIME.format(new Date(row.from))}</td>
                                                <td>{DATE_TIME.format(new Date(row.lastSeen))}</td>
                                                <td className={styles.source}>{row.source || '—'}</td>
                                            </tr>
                                        ))}
                                    </tbody>
                                </table>
                            </div>
                        </>
                    )}
                </section>
            )}

            {productId && loading && !loaded && <p className={styles.empty}>Cargando historial...</p>}
        </div>
    );
}
