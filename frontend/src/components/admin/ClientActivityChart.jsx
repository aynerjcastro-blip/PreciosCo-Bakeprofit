import { Bar, CartesianGrid, ComposedChart, Line, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import styles from './ClientActivityChart.module.css';

/*
 * Gráfica de clientes activos por periodo (HU-45, RF65).
 * Barras: clientes distintos con actividad en cada periodo. Línea: promedio de clientes activos por
 * día dentro de cada periodo (solo en semana y mes; por día coincidiría con las barras).
 */

const dayFormat = new Intl.DateTimeFormat('es-CO', { day: 'numeric', month: 'short' });
const monthFormat = new Intl.DateTimeFormat('es-CO', { month: 'short', year: '2-digit' });
const fullDayFormat = new Intl.DateTimeFormat('es-CO', { day: 'numeric', month: 'long', year: 'numeric' });
const longMonthFormat = new Intl.DateTimeFormat('es-CO', { month: 'long', year: 'numeric' });
const averageFormat = new Intl.NumberFormat('es-CO', { maximumFractionDigits: 2 });

/** «2026-11-29» como fecha local (new Date('2026-11-29') la correría un día atrás en Colombia). */
function parseDay(iso) {
    const [year, month, day] = iso.split('-').map(Number);
    return new Date(year, month - 1, day);
}

/** Etiqueta corta del eje X. */
function tickLabel(point, period) {
    const start = parseDay(point.start);
    return period === 'MONTH' ? monthFormat.format(start) : dayFormat.format(start);
}

/** Qué días abarca el punto, en palabras. */
function rangeLabel(point, period) {
    const start = parseDay(point.start);
    if (period === 'DAY') return fullDayFormat.format(start);
    if (period === 'MONTH') return longMonthFormat.format(start);
    return `${dayFormat.format(start)} – ${dayFormat.format(parseDay(point.end))}`;
}

const SERIES_NAME = { clients: 'Clientes activos', average: 'Promedio diario' };

function ChartTooltip({ active, payload, period, today }) {
    if (!active || !payload?.length) return null;
    const point = payload[0].payload;
    // Las fechas ISO se comparan como texto: el periodo sigue en curso si termina hoy o después
    const inProgress = point.end >= today && point.start <= today && period !== 'DAY';

    return (
        <div className={styles.tooltip}>
            <p className={styles.tooltipTitle}>
                {rangeLabel(point, period)}
                {inProgress && <span className={styles.tooltipTag}> · en curso</span>}
            </p>
            <p className={styles.tooltipRow}>
                <span className={`${styles.swatch} ${styles.swatchClients}`} aria-hidden="true" />
                {SERIES_NAME.clients}: <strong>{point.activeClients}</strong>
            </p>
            {period !== 'DAY' && (
                <p className={styles.tooltipRow}>
                    <span className={`${styles.swatch} ${styles.swatchAverage}`} aria-hidden="true" />
                    {SERIES_NAME.average}: <strong>{averageFormat.format(point.dailyAverage)}</strong>
                </p>
            )}
        </div>
    );
}

/**
 * @param {{
 *   points: {start: string, end: string, activeClients: number, dailyAverage: number}[],
 *   period: 'DAY'|'WEEK'|'MONTH',
 *   today: string
 * }} props `points` y `today` (último día del rango) vienen de la respuesta del endpoint de métricas
 */
export default function ClientActivityChart({ points, period, today }) {
    const showAverage = period !== 'DAY';
    const hasActivity = points.some((point) => point.activeClients > 0);
    const data = points.map((point) => ({ ...point, label: tickLabel(point, period) }));

    if (!hasActivity) {
        return (
            <p className={styles.empty} role="status">
                Aún no hay actividad de clientes registrada en este periodo.
            </p>
        );
    }

    return (
        <figure className={styles.figure}>
            <figcaption className={styles.legend}>
                <span className={styles.legendItem}>
                    <span className={`${styles.swatch} ${styles.swatchClients}`} aria-hidden="true" />
                    {SERIES_NAME.clients}
                </span>
                {showAverage && (
                    <span className={styles.legendItem}>
                        <span className={`${styles.swatch} ${styles.swatchAverage}`} aria-hidden="true" />
                        {SERIES_NAME.average}
                    </span>
                )}
            </figcaption>

            {/* La gráfica es solo visual; lectores de pantalla usan la tabla de abajo */}
            <div className={styles.chart} aria-hidden="true">
                <ResponsiveContainer width="100%" height="100%">
                    <ComposedChart data={data} margin={{ top: 8, right: 8, bottom: 0, left: 0 }}>
                        <CartesianGrid stroke="var(--border-color)" strokeDasharray="3 3" vertical={false} />
                        <XAxis
                            dataKey="label"
                            tick={{ fill: 'var(--text-muted)', fontSize: 12 }}
                            tickLine={false}
                            axisLine={{ stroke: 'var(--border-color)' }}
                            interval="preserveStartEnd"
                            minTickGap={16}
                        />
                        <YAxis
                            allowDecimals={false}
                            domain={[0, (dataMax) => Math.max(Math.ceil(dataMax), 1)]}
                            tick={{ fill: 'var(--text-muted)', fontSize: 12 }}
                            tickLine={false}
                            axisLine={false}
                            width={36}
                        />
                        <Tooltip
                            content={<ChartTooltip period={period} today={today} />}
                            cursor={{ fill: 'var(--border-color)', fillOpacity: 0.4 }}
                        />
                        {/* Sin animación: la gráfica se refresca sola cada 30 s y no debe «saltar» */}
                        <Bar
                            dataKey="activeClients"
                            name={SERIES_NAME.clients}
                            fill="var(--color-primary)"
                            radius={[4, 4, 0, 0]}
                            maxBarSize={40}
                            isAnimationActive={false}
                        />
                        {showAverage && (
                            <Line
                                dataKey="dailyAverage"
                                name={SERIES_NAME.average}
                                type="monotone"
                                stroke="var(--color-secondary)"
                                strokeWidth={2}
                                dot={{ r: 3, fill: 'var(--color-secondary)', strokeWidth: 0 }}
                                isAnimationActive={false}
                            />
                        )}
                    </ComposedChart>
                </ResponsiveContainer>
            </div>

            {/* El contenedor oculto (no la tabla): así el <caption> tampoco se ve fuera de la gráfica */}
            <div className={styles.srOnly}>
            <table>
                <caption>Clientes activos por {period === 'DAY' ? 'día' : period === 'WEEK' ? 'semana' : 'mes'}</caption>
                <thead>
                    <tr>
                        <th scope="col">Periodo</th>
                        <th scope="col">{SERIES_NAME.clients}</th>
                        <th scope="col">{SERIES_NAME.average}</th>
                    </tr>
                </thead>
                <tbody>
                    {points.map((point) => (
                        <tr key={point.start}>
                            <th scope="row">{rangeLabel(point, period)}</th>
                            <td>{point.activeClients}</td>
                            <td>{averageFormat.format(point.dailyAverage)}</td>
                        </tr>
                    ))}
                </tbody>
            </table>
            </div>
        </figure>
    );
}