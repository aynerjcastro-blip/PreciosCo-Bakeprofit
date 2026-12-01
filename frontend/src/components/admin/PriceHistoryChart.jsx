import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import styles from './PriceHistoryChart.module.css';
import { buildChartData, seriesColor, seriesKey } from './priceHistorySeries';

/*
 * Gráfica del historial de precios por tienda (HT-27, RF68).
 * Una línea escalonada por tienda: el precio se mantiene mientras estuvo vigente y salta al cambiar.
 * Donde la tienda no se observó más tiempo que el umbral, la línea se corta (no se inventa el precio).
 * Colores: paleta categórica validada (claro/oscuro), asignada a cada tienda en orden fijo.
 */

const COP = new Intl.NumberFormat('es-CO', { style: 'currency', currency: 'COP', maximumFractionDigits: 0 });
const COMPACT = new Intl.NumberFormat('es-CO', { notation: 'compact', maximumFractionDigits: 1 });
const DAY = new Intl.DateTimeFormat('es-CO', { day: 'numeric', month: 'short' });
const DAY_TIME = new Intl.DateTimeFormat('es-CO', {
    day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit',
});

function ChartTooltip({ active, payload, label, stores, hidden }) {
    if (!active || label == null) return null;
    const values = new Map((payload ?? []).map((item) => [item.dataKey, item.value]));
    const rows = stores
        .map((store, index) => ({ store, index, value: values.get(seriesKey(store.storeId)) }))
        .filter(({ store }) => !hidden.has(store.storeId));

    return (
        <div className={styles.tooltip}>
            <p className={styles.tooltipTitle}>{DAY_TIME.format(new Date(label))}</p>
            {rows.map(({ store, index, value }) => (
                <p key={store.storeId} className={styles.tooltipRow}>
                    <span className={styles.swatch} style={{ background: seriesColor(index) }} aria-hidden="true" />
                    <span className={styles.tooltipStore}>{store.storeName}</span>
                    <strong>{value == null ? 'sin dato' : COP.format(value)}</strong>
                </p>
            ))}
        </div>
    );
}

/**
 * @param {{
 *   stores: Array<{storeId: number, storeName: string, active: boolean, periods: Array}>,
 *   rangeStart: number|null,
 *   hidden: Set<number>,
 *   onToggle: (storeId: number) => void
 * }} props `hidden` son las tiendas ocultas con la leyenda; `rangeStart` en ms (null = todo)
 */
export default function PriceHistoryChart({ stores, rangeStart, hidden, onToggle }) {
    const { points, domain } = buildChartData(stores, rangeStart);
    const spanDays = (domain[1] - domain[0]) / 86_400_000;

    return (
        <figure className={`${styles.figure} viz-series`}>
            {/* Leyenda: identifica cada tienda (no solo el color) y permite ocultarla */}
            <figcaption className={styles.legend}>
                {stores.map((store, index) => {
                    const off = hidden.has(store.storeId);
                    return (
                        <button
                            key={store.storeId}
                            type="button"
                            className={`${styles.legendItem} ${off ? styles.legendOff : ''}`}
                            onClick={() => onToggle(store.storeId)}
                            aria-pressed={!off}
                            title={off ? 'Mostrar esta tienda' : 'Ocultar esta tienda'}
                        >
                            <span className={styles.swatch} style={{ background: seriesColor(index) }} aria-hidden="true" />
                            {store.storeName}
                            {!store.active && <span className={styles.inactive}> (inactiva)</span>}
                        </button>
                    );
                })}
            </figcaption>

            {/* La gráfica es visual; la tabla de abajo tiene los mismos datos para lectores de pantalla */}
            <div className={styles.chart} aria-hidden="true">
                <ResponsiveContainer width="100%" height="100%">
                    <LineChart data={points} margin={{ top: 8, right: 16, bottom: 0, left: 4 }}>
                        <CartesianGrid stroke="var(--border-color)" strokeDasharray="3 3" vertical={false} />
                        <XAxis
                            dataKey="t"
                            type="number"
                            scale="time"
                            domain={domain}
                            tickFormatter={(t) => (spanDays > 400
                                ? new Intl.DateTimeFormat('es-CO', { month: 'short', year: '2-digit' }).format(t)
                                : DAY.format(t))}
                            tick={{ fill: 'var(--text-muted)', fontSize: 12 }}
                            tickLine={false}
                            axisLine={{ stroke: 'var(--border-color)' }}
                            minTickGap={24}
                        />
                        <YAxis
                            domain={['auto', 'auto']}
                            tickFormatter={(v) => `$${COMPACT.format(v)}`}
                            tick={{ fill: 'var(--text-muted)', fontSize: 12 }}
                            tickLine={false}
                            axisLine={false}
                            width={56}
                        />
                        <Tooltip
                            content={<ChartTooltip stores={stores} hidden={hidden} />}
                            cursor={{ stroke: 'var(--text-muted)', strokeDasharray: '4 4' }}
                        />
                        {stores.map((store, index) => (
                            <Line
                                key={store.storeId}
                                dataKey={seriesKey(store.storeId)}
                                name={store.storeName}
                                type="stepAfter"
                                stroke={seriesColor(index)}
                                strokeWidth={2}
                                dot={false}
                                activeDot={{ r: 5, strokeWidth: 2, stroke: 'var(--bg-surface)' }}
                                connectNulls={false}
                                hide={hidden.has(store.storeId)}
                                isAnimationActive={false}
                            />
                        ))}
                    </LineChart>
                </ResponsiveContainer>
            </div>
        </figure>
    );
}
