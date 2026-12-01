import { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import PriceHistoryChart from '@/components/admin/PriceHistoryChart';
import { tableRows, seriesColor, summarize } from '@/components/admin/priceHistorySeries';
import KpiCard, { KpiGrid } from '@/components/admin/KpiCard';
import SegmentedControl from '@/components/admin/SegmentedControl';
import { ChartLineIcon, StoreIcon, TagIcon, TrendDownIcon, TrendUpIcon } from '@/components/admin/AdminIcons';
import adminStyles from '@/components/admin/Admin.module.css';
import styles from '@/components/admin/AdminPriceHistory.module.css';
import { getPriceHistory, getProductRankings } from '@/api/admin';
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
const COMPACT_COP = new Intl.NumberFormat('es-CO', {
    style: 'currency', currency: 'COP', notation: 'compact', maximumFractionDigits: 1,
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

const PERCENT = new Intl.NumberFormat('es-CO', { style: 'percent', maximumFractionDigits: 1, signDisplay: 'exceptZero' });

/** Tarjetas con las cifras clave del producto en el rango elegido. */
function HistoryKpis({ summary }) {
    if (!summary) return null;
    const { lowestNow, storesNow, storesTotal, change, rangeMin, rangeMax } = summary;
    const changeTrend = change && {
        direction: change.ratio < 0 ? 'down' : change.ratio > 0 ? 'up' : 'flat',
        // Para quien compra, que baje el precio es bueno
        good: change.ratio === 0 ? undefined : change.ratio < 0,
        text: change.ratio === 0 ? 'sin cambio' : `${PERCENT.format(change.ratio)} en el rango`,
    };

    return (
        <KpiGrid label="Cifras clave del producto">
            <KpiCard
                icon={TagIcon}
                label="Precio más bajo hoy"
                value={lowestNow ? COP.format(lowestNow.value) : 'Sin dato'}
                hint={lowestNow ? `en ${lowestNow.storeName}` : 'Ninguna tienda lo confirmó recientemente'}
            />
            <KpiCard
                icon={change && change.ratio > 0 ? TrendUpIcon : TrendDownIcon}
                label="Variación"
                value={change ? COP.format(change.to - change.from) : '—'}
                trend={changeTrend || undefined}
                hint={change ? `desde ${COP.format(change.from)}` : 'Sin precio al inicio del rango'}
            />
            <KpiCard
                icon={StoreIcon}
                label="Tiendas con precio vigente"
                value={`${storesNow} de ${storesTotal}`}
                hint={storesNow < storesTotal ? 'Algunas dejaron de reportar' : 'Todas reportan precio'}
            />
            <KpiCard
                icon={ChartLineIcon}
                label="Rango de precios"
                value={rangeMin && rangeMax && rangeMin.value !== rangeMax.value
                    ? `${COMPACT_COP.format(rangeMin.value)} – ${COMPACT_COP.format(rangeMax.value)}`
                    : rangeMin ? COP.format(rangeMin.value) : '—'}
                hint={rangeMin ? `mínimo en ${rangeMin.storeName}, ${DAY.format(new Date(`${rangeMin.date.slice(0, 10)}T00:00:00Z`))}` : null}
            />
        </KpiGrid>
    );
}

/** Pantalla inicial: qué hace la sección y accesos rápidos a los productos más seguidos. */
function StartHere({ onPick }) {
    const [popular, setPopular] = useState(null);

    useEffect(() => {
        const controller = new AbortController();
        getProductRankings('DAYS_30', controller.signal)
            .then((data) => setPopular(data.mostFollowed.slice(0, 6)))
            .catch((e) => {
                if (e.name !== 'AbortError') setPopular([]);
            });
        return () => controller.abort();
    }, []);

    return (
        <section className={adminStyles.card}>
            <div className={adminStyles.emptyState}>
                <span className={adminStyles.emptyIcon}><ChartLineIcon size={22} /></span>
                <p className={adminStyles.emptyTitle}>Elige un producto</p>
                <p className={adminStyles.emptyText}>
                    Verás una línea por tienda con cada cambio de precio, cuándo se registró y de qué fuente salió.
                </p>
                {popular?.length > 0 && (
                    <div className={styles.quickPicks}>
                        <p className={styles.quickTitle}>Los más seguidos</p>
                        <ul className={styles.chips}>
                            {popular.map((p) => (
                                <li key={p.productId}>
                                    <button type="button" className={styles.chip} onClick={() => onPick(p.productId)}>
                                        {p.name}
                                    </button>
                                </li>
                            ))}
                        </ul>
                    </div>
                )}
            </div>
        </section>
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

    const summary = useMemo(
        () => (data && data.stores.length ? summarize(data.stores, data) : null),
        [data],
    );

    function pick(id) {
        setParams({ producto: String(id) });
    }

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

            <ProductPicker onPick={pick} />

            {!productId && <StartHere onPick={pick} />}

            {error && (
                <div className={`${adminStyles.notice} ${adminStyles.noticeError}`} role="alert">
                    <span>{errorMessage(error)}</span>
                </div>
            )}

            {productId && loaded && (
                <>
                    <section className={`${adminStyles.card} ${styles.productCard}`} aria-labelledby="ph-product">
                        {loading && <div className={adminStyles.loadingBar} role="progressbar" aria-label="Cargando historial" />}
                        <div className={styles.cardHeader}>
                            <div className={styles.productHead}>
                                <span className={styles.productIcon}><TagIcon size={20} /></span>
                                <div>
                                    <h2 id="ph-product" className={styles.product}>{data.productName}</h2>
                                    <p className={styles.productMeta}>
                                        {[data.brand, data.category, data.unit].filter(Boolean).join(' · ') || 'Sin marca ni categoría'}
                                    </p>
                                </div>
                            </div>
                            <SegmentedControl
                                label="Rango de fechas"
                                options={RANGES}
                                value={days}
                                onChange={setDays}
                                disabled={loading}
                            />
                        </div>
                    </section>

                    {stores.length > 0 && <HistoryKpis summary={summary} />}

                    {stores.length === 0 ? (
                        <section className={adminStyles.card}>
                            <div className={adminStyles.emptyState} role="status">
                                <span className={adminStyles.emptyIcon}><ChartLineIcon size={22} /></span>
                                <p className={adminStyles.emptyTitle}>Sin precios en este rango</p>
                                <p className={adminStyles.emptyText}>
                                    {data.from
                                        ? `No hay precios registrados de este producto desde el ${DAY.format(new Date(`${data.from}T00:00:00Z`))}. Prueba con «Todo».`
                                        : 'Este producto todavía no tiene precios registrados en ninguna tienda.'}
                                </p>
                            </div>
                        </section>
                    ) : (
                        <>
                            <section className={`${adminStyles.card} ${styles.section}`} aria-labelledby="ph-chart">
                                <h3 id="ph-chart" className={adminStyles.sectionTitle}>Evolución por tienda</h3>
                                <p className={`${adminStyles.sectionHint} ${styles.sectionHintGap}`}>
                                    La línea se corta cuando una tienda pasó más de {Math.round(data.gapThresholdHours / 24)} días
                                    sin confirmar su precio. Toca una tienda para ocultarla o mostrarla.
                                </p>
                                <PriceHistoryChart stores={stores} rangeStart={rangeStart} hidden={hidden} onToggle={toggle} />
                            </section>

                            <section className={adminStyles.card} aria-labelledby="ph-table">
                                <div className={styles.section}>
                                    <h3 id="ph-table" className={adminStyles.sectionTitle}>Precios registrados</h3>
                                    <p className={adminStyles.sectionHint}>
                                        {rows.length} {rows.length === 1 ? 'periodo' : 'periodos'} de precio, del más reciente al más antiguo.
                                    </p>
                                </div>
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
                            </section>
                        </>
                    )}
                </>
            )}

            {productId && loading && !loaded && <p className={styles.empty}>Cargando historial...</p>}
        </div>
    );
}
