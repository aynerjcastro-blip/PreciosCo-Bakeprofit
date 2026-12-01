import { useState } from 'react';
import RankingCard from '@/components/admin/RankingCard';
import adminStyles from '@/components/admin/Admin.module.css';
import styles from '@/components/admin/AdminRankings.module.css';
import { useProductRankings } from '@/hooks/useProductRankings';

const PERIODS = [
    { value: 'DAYS_7', label: '7 días' },
    { value: 'DAYS_30', label: '30 días' },
    { value: 'DAYS_90', label: '90 días' },
];

// La hora y los días se muestran en Colombia, igual que en las métricas de clientes
const timeFormat = new Intl.DateTimeFormat('es-CO', { timeStyle: 'medium', timeZone: 'America/Bogota' });
const dayFormat = new Intl.DateTimeFormat('es-CO', { day: 'numeric', month: 'short', timeZone: 'UTC' });

/** «2026-11-29» -> «29 nov». Se formatea en UTC para que el día no se corra por la zona horaria. */
function formatDay(isoDay) {
    return dayFormat.format(new Date(`${isoDay}T00:00:00Z`));
}

function errorMessage(error) {
    if (error.status === 401) return 'Tu sesión expiró. Inicia sesión de nuevo.';
    if (error.status === 403) return 'No tienes permiso para ver los rankings.';
    return error.message;
}

/**
 * Rankings de productos para el administrador (HU-46, RF66): los más seguidos y los más buscados, con
 * su conteo, de mayor a menor. El periodo (7, 30 o 90 días) afecta solo a las búsquedas. No se
 * actualiza solo: se recarga con el botón «Actualizar».
 */
export default function AdminRankings() {
    const [period, setPeriod] = useState('DAYS_30');
    const { data, error, loading, refreshing, lastUpdated, refresh } = useProductRankings(period);

    // Las búsquedas solo se muestran si son del periodo elegido; los seguidos no dependen de él
    const searched = data?.period === period ? data : null;
    const failure = error ? errorMessage(error) : null;
    const selected = PERIODS.find((option) => option.value === period);
    const top = data?.limit ?? 10;

    return (
        <div className={adminStyles.page}>
            <header className={adminStyles.header}>
                <div>
                    <h1 className={adminStyles.title}>Rankings de productos</h1>
                    <p className={adminStyles.subtitle}>
                        Los productos que generan más interés: los más seguidos y los más buscados.
                    </p>
                </div>
                <button type="button" className={adminStyles.secondary} onClick={refresh} disabled={loading}>
                    {refreshing ? 'Actualizando...' : 'Actualizar'}
                </button>
            </header>

            {error && data && (
                <div className={`${adminStyles.notice} ${adminStyles.noticeWarning}`} role="status">
                    <span>No se pudo actualizar: {failure} Se muestran los últimos datos recibidos.</span>
                </div>
            )}

            <div className={styles.grid}>
                <RankingCard
                    title="Productos más seguidos"
                    hint={`Top ${top} · conteo vigente, no depende del periodo. Incluye avisos pausados o bloqueados por el plan.`}
                    unit={{ one: 'seguimiento', other: 'seguimientos' }}
                    items={data?.mostFollowed ?? null}
                    loading={loading && !data}
                    errorMessage={data ? null : failure}
                    emptyText="Todavía no hay productos seguidos."
                />

                <RankingCard
                    title="Productos más buscados"
                    hint={
                        searched
                            ? `Top ${top} · abiertos desde los resultados, del ${formatDay(searched.from)} al ${formatDay(searched.to)}.`
                            : `Top ${top} · abiertos desde los resultados, últimos ${selected.label}.`
                    }
                    unit={{ one: 'búsqueda', other: 'búsquedas' }}
                    items={searched?.mostSearched ?? null}
                    loading={loading && !searched}
                    errorMessage={searched ? null : failure}
                    emptyText="Todavía no hay búsquedas registradas en este periodo."
                >
                    <div className={styles.periods} role="group" aria-label="Periodo de las búsquedas">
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
                </RankingCard>
            </div>

            {lastUpdated && (
                <p className={styles.updated}>
                    Actualizado a las {timeFormat.format(new Date(lastUpdated))} · usa «Actualizar» para recargar
                </p>
            )}
        </div>
    );
}