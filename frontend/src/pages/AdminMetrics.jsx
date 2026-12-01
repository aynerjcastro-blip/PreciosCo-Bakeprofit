import { useState } from 'react';
import ClientActivityChart from '@/components/admin/ClientActivityChart';
import KpiCard, { KpiGrid } from '@/components/admin/KpiCard';
import SegmentedControl from '@/components/admin/SegmentedControl';
import { ActivityIcon, AverageIcon, PulseIcon, RefreshIcon, TrophyIcon } from '@/components/admin/AdminIcons';
import adminStyles from '@/components/admin/Admin.module.css';
import styles from '@/components/admin/AdminMetrics.module.css';
import { METRICS_REFRESH_MS, useClientMetrics } from '@/hooks/useClientMetrics';

const PERIODS = [
    { value: 'DAY', label: 'Por día', hint: 'Últimos 30 días', current: 'Activos hoy', unit: 'día' },
    { value: 'WEEK', label: 'Por semana', hint: 'Últimas 12 semanas', current: 'Activos esta semana', unit: 'semana' },
    { value: 'MONTH', label: 'Por mes', hint: 'Últimos 12 meses', current: 'Activos este mes', unit: 'mes' },
];

const numberFormat = new Intl.NumberFormat('es-CO', { maximumFractionDigits: 2 });
// La hora se muestra en Colombia, igual que los días de las métricas
const timeFormat = new Intl.DateTimeFormat('es-CO', { timeStyle: 'medium', timeZone: 'America/Bogota' });
const dayFormat = new Intl.DateTimeFormat('es-CO', { day: 'numeric', month: 'short', timeZone: 'UTC' });
const monthFormat = new Intl.DateTimeFormat('es-CO', { month: 'long', year: 'numeric', timeZone: 'UTC' });

function errorMessage(error) {
    if (error.status === 401) return 'Tu sesión expiró. Inicia sesión de nuevo.';
    if (error.status === 403) return 'No tienes permiso para ver las métricas.';
    return error.message;
}

/** Fecha del punto pico en palabras («29 nov», «semana del 24 nov», «noviembre de 2026»). */
function peakLabel(point, period) {
    const start = new Date(`${point.start}T00:00:00Z`);
    if (period === 'MONTH') return monthFormat.format(start);
    if (period === 'WEEK') return `semana del ${dayFormat.format(start)}`;
    return dayFormat.format(start);
}

/**
 * Métricas de clientes activos para el administrador (HU-45, RF65): clientes en línea ahora, clientes
 * activos por día, semana o mes, su promedio diario y el pico del periodo. Se actualiza sola cada 30 s.
 */
export default function AdminMetrics() {
    const [period, setPeriod] = useState('DAY');
    const { data, error, loading, refreshing, lastUpdated, refresh } = useClientMetrics(period);

    const selected = PERIODS.find((option) => option.value === period);
    const points = data?.points ?? [];
    const lastPoint = points[points.length - 1];
    const peak = points.reduce((best, p) => (best == null || p.activeClients > best.activeClients ? p : best), null);
    const activePeriods = points.filter((p) => p.activeClients > 0).length;

    return (
        <div className={adminStyles.page}>
            <header className={adminStyles.header}>
                <div>
                    <h1 className={adminStyles.title}>Métricas de clientes</h1>
                    <p className={adminStyles.subtitle}>
                        Cuántos clientes usan PreciosCo: quién está en línea ahora y cómo evoluciona la actividad.
                    </p>
                </div>
                <div className={adminStyles.headerActions}>
                    <button
                        type="button"
                        className={`${adminStyles.secondary} ${adminStyles.withIcon}`}
                        onClick={refresh}
                        disabled={loading}
                    >
                        <RefreshIcon size={17} />
                        {refreshing ? 'Actualizando...' : 'Actualizar'}
                    </button>
                </div>
            </header>

            {error && data && (
                <div className={`${adminStyles.notice} ${adminStyles.noticeWarning}`} role="status">
                    <span>No se pudo actualizar: {errorMessage(error)} Se muestran los últimos datos recibidos.</span>
                </div>
            )}

            <KpiGrid label="Resumen de actividad">
                <KpiCard
                    icon={PulseIcon}
                    live
                    label="En línea ahora"
                    value={data ? numberFormat.format(data.onlineNow) : null}
                    loading={!data}
                    hint="Actividad en los últimos 5 minutos"
                />
                <KpiCard
                    icon={ActivityIcon}
                    label={selected.current}
                    value={lastPoint ? numberFormat.format(lastPoint.activeClients) : null}
                    loading={!data}
                    hint="Clientes distintos con actividad"
                />
                <KpiCard
                    icon={AverageIcon}
                    label="Promedio diario"
                    value={data ? numberFormat.format(data.averageDailyActive) : null}
                    loading={!data}
                    hint={`Clientes activos por día · ${selected.hint.toLowerCase()}`}
                />
                <KpiCard
                    icon={TrophyIcon}
                    label={`Pico por ${selected.unit}`}
                    value={peak ? numberFormat.format(peak.activeClients) : null}
                    loading={!data}
                    hint={peak && peak.activeClients > 0 ? peakLabel(peak, period) : 'Sin actividad en el periodo'}
                />
            </KpiGrid>

            <section className={adminStyles.card} aria-labelledby="metrics-chart-title">
                {loading && <div className={adminStyles.loadingBar} role="progressbar" aria-label="Cargando métricas" />}

                <div className={styles.chartHeader}>
                    <div>
                        <h2 id="metrics-chart-title" className={adminStyles.sectionTitle}>
                            Clientes activos {selected.label.toLowerCase()}
                        </h2>
                        <p className={adminStyles.sectionHint}>
                            {selected.hint}
                            {data && ` · con actividad en ${activePeriods} de ${points.length} periodos`}
                        </p>
                    </div>
                    <SegmentedControl
                        label="Periodo de la gráfica"
                        options={PERIODS}
                        value={period}
                        onChange={setPeriod}
                    />
                </div>

                {error && !data ? (
                    <p className={`${adminStyles.state} ${adminStyles.stateError}`} role="alert">
                        {errorMessage(error)}
                    </p>
                ) : data === null ? (
                    <p className={adminStyles.state}>Cargando métricas...</p>
                ) : (
                    <div className={styles.chartBody}>
                        <ClientActivityChart points={data.points} period={period} today={data.to} />
                    </div>
                )}
            </section>

            {lastUpdated && (
                <p className={adminStyles.updated}>
                    Actualizado a las {timeFormat.format(new Date(lastUpdated))} · se actualiza solo cada{' '}
                    {METRICS_REFRESH_MS / 1000} segundos
                </p>
            )}
        </div>
    );
}
