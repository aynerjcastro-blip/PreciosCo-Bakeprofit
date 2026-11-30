import { useState } from 'react';
import ClientActivityChart from '@/components/admin/ClientActivityChart';
import adminStyles from '@/components/admin/Admin.module.css';
import styles from '@/components/admin/AdminMetrics.module.css';
import { METRICS_REFRESH_MS, useClientMetrics } from '@/hooks/useClientMetrics';

const PERIODS = [
    { value: 'DAY', label: 'Por día', hint: 'Últimos 30 días', current: 'Activos hoy' },
    { value: 'WEEK', label: 'Por semana', hint: 'Últimas 12 semanas', current: 'Activos esta semana' },
    { value: 'MONTH', label: 'Por mes', hint: 'Últimos 12 meses', current: 'Activos este mes' },
];

const numberFormat = new Intl.NumberFormat('es-CO', { maximumFractionDigits: 2 });
// La hora se muestra en Colombia, igual que los días de las métricas
const timeFormat = new Intl.DateTimeFormat('es-CO', { timeStyle: 'medium', timeZone: 'America/Bogota' });

function errorMessage(error) {
    if (error.status === 401) return 'Tu sesión expiró. Inicia sesión de nuevo.';
    if (error.status === 403) return 'No tienes permiso para ver las métricas.';
    return error.message;
}

/**
 * Métricas de clientes activos para el administrador (HU-45, RF65): clientes en línea ahora, clientes
 * activos por día, semana o mes y su promedio diario. Se actualiza sola cada 30 s.
 */
export default function AdminMetrics() {
    const [period, setPeriod] = useState('DAY');
    const { data, error, loading, refreshing, lastUpdated, refresh } = useClientMetrics(period);

    const selected = PERIODS.find((option) => option.value === period);
    const lastPoint = data?.points[data.points.length - 1];

    return (
        <div className={adminStyles.page}>
            <header className={adminStyles.header}>
                <div>
                    <h1 className={adminStyles.title}>Métricas de clientes</h1>
                    <p className={adminStyles.subtitle}>
                        Clientes activos y promedios de actividad de PreciosCo.
                    </p>
                </div>
                <button type="button" className={adminStyles.secondary} onClick={refresh} disabled={loading}>
                    {refreshing ? 'Actualizando...' : 'Actualizar'}
                </button>
            </header>

            {error && data && (
                <div className={`${adminStyles.notice} ${adminStyles.noticeWarning}`} role="status">
                    <span>No se pudo actualizar: {errorMessage(error)} Se muestran los últimos datos recibidos.</span>
                </div>
            )}

            <dl className={styles.stats}>
                <div className={styles.stat}>
                    <dt className={styles.statLabel}>En línea ahora</dt>
                    <dd className={styles.statValue}>{data ? numberFormat.format(data.onlineNow) : '—'}</dd>
                    <dd className={styles.statHint}>Actividad en los últimos 5 minutos</dd>
                </div>
                <div className={styles.stat}>
                    <dt className={styles.statLabel}>{selected.current}</dt>
                    <dd className={styles.statValue}>{lastPoint ? numberFormat.format(lastPoint.activeClients) : '—'}</dd>
                    <dd className={styles.statHint}>Clientes distintos con actividad</dd>
                </div>
                <div className={styles.stat}>
                    <dt className={styles.statLabel}>Promedio diario</dt>
                    <dd className={styles.statValue}>{data ? numberFormat.format(data.averageDailyActive) : '—'}</dd>
                    <dd className={styles.statHint}>Clientes activos por día · {selected.hint.toLowerCase()}</dd>
                </div>
            </dl>

            <div className={styles.periods} role="group" aria-label="Periodo de la gráfica">
                {PERIODS.map((option) => (
                    <button
                        key={option.value}
                        type="button"
                        className={`${styles.period} ${option.value === period ? styles.periodActive : ''}`}
                        aria-pressed={option.value === period}
                        onClick={() => setPeriod(option.value)}
                    >
                        {option.label}
                    </button>
                ))}
            </div>

            <section className={adminStyles.card} aria-label="Gráfica de clientes activos">
                {loading && <div className={adminStyles.loadingBar} role="progressbar" aria-label="Cargando métricas" />}

                {error && !data ? (
                    <p className={`${adminStyles.state} ${adminStyles.stateError}`} role="alert">
                        {errorMessage(error)}
                    </p>
                ) : data === null ? (
                    <p className={adminStyles.state}>Cargando métricas...</p>
                ) : (
                    <div className={styles.chartBody}>
                        <h2 className={styles.chartTitle}>Clientes activos {selected.label.toLowerCase()}</h2>
                        <p className={styles.chartHint}>{selected.hint}</p>
                        <ClientActivityChart points={data.points} period={period} today={data.to} />
                    </div>
                )}
            </section>

            {lastUpdated && (
                <p className={styles.updated}>
                    Actualizado a las {timeFormat.format(new Date(lastUpdated))} · se actualiza solo cada{' '}
                    {METRICS_REFRESH_MS / 1000} segundos
                </p>
            )}
        </div>
    );
}