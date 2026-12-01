import styles from './KpiCard.module.css';
import { MinusIcon, TrendDownIcon, TrendUpIcon } from './AdminIcons';

/**
 * Tarjeta de cifra clave (KPI) del panel. Se usa en Clientes, Métricas e Historial de precios.
 * La tendencia nunca depende solo del color: lleva flecha y texto.
 *
 * @param {{
 *   icon?: React.ComponentType, label: string, value: React.ReactNode, hint?: React.ReactNode,
 *   trend?: {direction: 'up'|'down'|'flat', text: string, good?: boolean},
 *   loading?: boolean, live?: boolean
 * }} props `trend.good` indica si la dirección es buena (verde) o mala (rojo); sin él va neutra.
 *   `live` muestra un punto de "en vivo" junto a la etiqueta.
 */
export default function KpiCard({ icon: Icon, label, value, hint, trend, loading = false, live = false }) {
    const TrendIcon = trend?.direction === 'up' ? TrendUpIcon : trend?.direction === 'down' ? TrendDownIcon : MinusIcon;
    const tone = trend == null || trend.good == null ? styles.trendNeutral : trend.good ? styles.trendGood : styles.trendBad;

    return (
        <div className={styles.card}>
            <div className={styles.top}>
                <dt className={styles.label}>
                    {live && <span className={styles.live} aria-hidden="true" />}
                    {label}
                </dt>
                {Icon && <span className={styles.icon}><Icon size={18} /></span>}
            </div>
            <dd className={styles.value}>
                {loading ? <span className={styles.skeleton} aria-label="Cargando" /> : value}
            </dd>
            {(hint || trend) && (
                <dd className={styles.foot}>
                    {trend && !loading && (
                        <span className={`${styles.trend} ${tone}`}>
                            <TrendIcon size={14} />
                            {trend.text}
                        </span>
                    )}
                    {hint && <span className={styles.hint}>{hint}</span>}
                </dd>
            )}
        </div>
    );
}

/** Rejilla de tarjetas KPI (lista de descripción, para lectores de pantalla). */
export function KpiGrid({ children, label }) {
    return <dl className={styles.grid} aria-label={label}>{children}</dl>;
}
