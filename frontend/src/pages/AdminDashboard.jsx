import { useEffect, useState } from 'react';
import { activateUser, deactivateUser, deleteUser, getUserSummary } from '@/api/admin';
import ConfirmDialog from '@/components/admin/ConfirmDialog';
import KpiCard, { KpiGrid } from '@/components/admin/KpiCard';
import { CalendarIcon, DownloadIcon, PlusIcon, StarIcon, UserCheckIcon, UsersIcon } from '@/components/admin/AdminIcons';
import { exportUsersCsv } from '@/components/admin/exportUsersCsv';
import UserFilters from '@/components/admin/UserFilters';
import UserFormDialog from '@/components/admin/UserFormDialog';
import UserHistoryDialog from '@/components/admin/UserHistoryDialog';
import UsersTable from '@/components/admin/UsersTable';
import styles from '@/components/admin/Admin.module.css';
import { useAdminUsers } from '@/hooks/useAdminUsers';

// Espera tras la última tecla antes de consultar, para no pedir una página por cada letra
const SEARCH_DEBOUNCE_MS = 350;

const NOTICE_CLASS = {
    success: styles.noticeSuccess,
    warning: styles.noticeWarning,
    error: styles.noticeError,
};

function errorMessage(error) {
    if (error.status === 401) return 'Tu sesión expiró. Inicia sesión de nuevo.';
    if (error.status === 403) return 'No tienes permiso para administrar clientes.';
    return error.message;
}

const integer = new Intl.NumberFormat('es-CO');
const percent = new Intl.NumberFormat('es-CO', { style: 'percent', maximumFractionDigits: 0 });
const monthName = new Intl.DateTimeFormat('es-CO', { month: 'long', timeZone: 'UTC' });

/** Nombre del mes anterior a `monthStart` («2026-11-01» -> «octubre»). */
function previousMonthName(monthStart) {
    const [y, m] = monthStart.split('-').map(Number);
    return monthName.format(new Date(Date.UTC(y, m - 2, 1)));
}

/** Resumen de clientes para las tarjetas; se vuelve a pedir con `reloadKey`. */
function useUserSummary(reloadKey) {
    const [result, setResult] = useState({ key: null, data: null });
    useEffect(() => {
        const controller = new AbortController();
        getUserSummary(controller.signal)
            .then((data) => setResult({ key: reloadKey, data }))
            .catch((error) => {
                if (error.name !== 'AbortError') setResult((prev) => ({ key: reloadKey, data: prev.data }));
            });
        return () => controller.abort();
    }, [reloadKey]);
    return result.data;
}

/** Tendencia de registros del mes frente al anterior: flecha + texto (nunca solo color). */
function registrationsTrend(summary) {
    const diff = summary.registeredThisMonth - summary.registeredLastMonth;
    const prev = previousMonthName(summary.monthStart);
    if (diff === 0) return { direction: 'flat', text: `igual que ${prev}` };
    return {
        direction: diff > 0 ? 'up' : 'down',
        good: diff > 0,
        text: `${diff > 0 ? '+' : '−'}${integer.format(Math.abs(diff))} vs ${prev}`,
    };
}

/**
 * Panel del administrador para gestionar las cuentas de clientes (HU-44, SCRUM-378):
 * lista con filtros y acciones de crear, editar, activar, desactivar, eliminar y ver historial.
 */
export default function AdminDashboard() {
    const [searchText, setSearchText] = useState('');
    const [q, setQ] = useState('');
    const [active, setActive] = useState('');
    const [plan, setPlan] = useState('');
    const [page, setPage] = useState(0);
    // Sube cada vez que algo cambia en el servidor para volver a pedir la lista
    const [reloadKey, setReloadKey] = useState(0);
    // Diálogo abierto: { type: 'create' | 'edit' | 'deactivate' | 'delete' | 'history', user? }
    const [dialog, setDialog] = useState(null);
    const [notice, setNotice] = useState(null);
    const [busyId, setBusyId] = useState(null);

    const [exporting, setExporting] = useState(false);

    const { data, error, loading } = useAdminUsers({ q, active, plan }, page, reloadKey);
    const summary = useUserSummary(reloadKey);
    const users = data?.content ?? null;
    const pageInfo = data?.page;
    const filtered = Boolean(q || active || plan);

    const handleExport = async () => {
        setExporting(true);
        setNotice(null);
        try {
            const count = await exportUsersCsv({ q, active, plan });
            setNotice({
                kind: 'success',
                text: `Se descargó un CSV con ${integer.format(count)} ${count === 1 ? 'cliente' : 'clientes'}`
                    + `${filtered ? ' que cumplen los filtros' : ''}.`,
            });
        } catch (err) {
            setNotice({ kind: 'error', text: `No se pudo exportar: ${errorMessage(err)}` });
        } finally {
            setExporting(false);
        }
    };

    // El texto buscado se aplica tras una pausa y siempre vuelve a la primera página
    useEffect(() => {
        const timer = setTimeout(() => {
            setQ(searchText.trim());
            setPage(0);
        }, SEARCH_DEBOUNCE_MS);
        return () => clearTimeout(timer);
    }, [searchText]);

    const reload = () => setReloadKey((current) => current + 1);
    const closeDialog = () => setDialog(null);

    const handleActive = (value) => {
        setActive(value);
        setPage(0);
    };

    const handlePlan = (value) => {
        setPlan(value);
        setPage(0);
    };

    const handleActivate = async (user) => {
        setBusyId(user.id);
        setNotice(null);
        try {
            await activateUser(user.id);
            setNotice({ kind: 'success', text: `La cuenta de ${user.name} quedó activa.` });
            reload();
        } catch (err) {
            setNotice({ kind: 'error', text: errorMessage(err) });
        } finally {
            setBusyId(null);
        }
    };

    // Las dos acciones con confirmación lanzan el error: ConfirmDialog lo muestra y sigue abierto
    const handleDeactivate = async (user) => {
        await deactivateUser(user.id);
        setDialog(null);
        setNotice({ kind: 'success', text: `La cuenta de ${user.name} quedó inactiva. Su sesión se cerró.` });
        reload();
    };

    const handleDelete = async (user) => {
        await deleteUser(user.id);
        setDialog(null);
        setNotice({ kind: 'success', text: `La cuenta de ${user.name} fue eliminada.` });
        reload();
    };

    const handleSaved = (result) => {
        setDialog(null);
        const name = result.user.name;

        if (result.kind === 'created') {
            setNotice(result.emailSent
                ? { kind: 'success', text: `Cuenta de ${name} creada. Le enviamos un correo para que elija su contraseña.` }
                : {
                    kind: 'warning',
                    text: `Cuenta de ${name} creada, pero no se pudo enviar el correo. `
                        + 'Puede entrar con «¿Olvidaste tu contraseña?» usando ese correo.',
                });
            // Los clientes nuevos salen primero en la lista
            setPage(0);
        } else {
            setNotice({
                kind: 'success',
                text: result.emailChanged
                    ? `Datos de ${name} actualizados. Como cambió su correo, deberá iniciar sesión de nuevo con el correo nuevo.`
                    : `Datos de ${name} actualizados.`,
            });
        }
        reload();
    };

    return (
        <div className={styles.page}>
            <header className={styles.header}>
                <div>
                    <h1 className={styles.title}>Clientes</h1>
                    <p className={styles.subtitle}>
                        Administra las cuentas de los clientes de PreciosCo: planes, estado de acceso e historial de
                        cambios.
                    </p>
                </div>
                <div className={styles.headerActions}>
                    <button
                        type="button"
                        className={`${styles.secondary} ${styles.withIcon}`}
                        onClick={handleExport}
                        disabled={exporting || pageInfo?.totalElements === 0}
                        aria-describedby="export-hint"
                    >
                        <DownloadIcon size={17} />
                        {exporting ? 'Exportando...' : 'Exportar CSV'}
                    </button>
                    <span id="export-hint" className={styles.srOnly}>
                        Descarga los clientes que cumplen los filtros actuales
                    </span>
                    <button
                        type="button"
                        className={`${styles.primary} ${styles.withIcon}`}
                        onClick={() => setDialog({ type: 'create' })}
                    >
                        <PlusIcon size={17} />
                        Nuevo cliente
                    </button>
                </div>
            </header>

            <KpiGrid label="Resumen de clientes">
                <KpiCard
                    icon={UsersIcon}
                    label="Total clientes"
                    value={summary ? integer.format(summary.total) : null}
                    loading={!summary}
                    hint="Cuentas de clientes registradas"
                />
                <KpiCard
                    icon={UserCheckIcon}
                    label="Clientes activos"
                    value={summary ? integer.format(summary.active) : null}
                    loading={!summary}
                    hint={summary && summary.total > 0
                        ? `${percent.format(summary.active / summary.total)} del total · ${integer.format(summary.total - summary.active)} inactivos`
                        : 'Pueden iniciar sesión'}
                />
                <KpiCard
                    icon={StarIcon}
                    label="Plan Premium"
                    value={summary ? integer.format(summary.premium) : null}
                    loading={!summary}
                    hint={summary && summary.total > 0
                        ? `${percent.format(summary.premium / summary.total)} de los clientes`
                        : 'Clientes con suscripción'}
                />
                <KpiCard
                    icon={CalendarIcon}
                    label="Registros del mes"
                    value={summary ? integer.format(summary.registeredThisMonth) : null}
                    loading={!summary}
                    trend={summary ? registrationsTrend(summary) : undefined}
                    hint={summary ? `desde el 1 de ${monthName.format(new Date(`${summary.monthStart}T00:00:00Z`))}` : null}
                />
            </KpiGrid>

            {notice && (
                <div
                    className={`${styles.notice} ${NOTICE_CLASS[notice.kind]}`}
                    role={notice.kind === 'error' ? 'alert' : 'status'}
                >
                    <span>{notice.text}</span>
                    <button
                        type="button"
                        className={styles.noticeClose}
                        aria-label="Cerrar aviso"
                        onClick={() => setNotice(null)}
                    >
                        ×
                    </button>
                </div>
            )}

            <UserFilters
                searchText={searchText}
                onSearchText={setSearchText}
                active={active}
                onActive={handleActive}
                plan={plan}
                onPlan={handlePlan}
            />

            <section className={styles.card} aria-label="Lista de clientes">
                {loading && <div className={styles.loadingBar} role="progressbar" aria-label="Cargando clientes" />}

                {error ? (
                    <p className={`${styles.state} ${styles.stateError}`} role="alert">{errorMessage(error)}</p>
                ) : users === null ? (
                    <p className={styles.state}>Cargando clientes...</p>
                ) : users.length === 0 ? (
                    <div className={styles.state}>
                        <p>
                            {page > 0
                                ? 'Esta página ya no tiene clientes.'
                                : 'No hay clientes que coincidan con la búsqueda.'}
                        </p>
                        {page > 0 && (
                            <button type="button" className={styles.secondary} onClick={() => setPage(0)}>
                                Volver a la primera página
                            </button>
                        )}
                    </div>
                ) : (
                    <UsersTable
                        users={users}
                        busyId={busyId}
                        onEdit={(user) => setDialog({ type: 'edit', user })}
                        onHistory={(user) => setDialog({ type: 'history', user })}
                        onActivate={handleActivate}
                        onDeactivate={(user) => setDialog({ type: 'deactivate', user })}
                        onDelete={(user) => setDialog({ type: 'delete', user })}
                    />
                )}

                {pageInfo && pageInfo.totalPages > 0 && (
                    <div className={styles.pager}>
                        <span>
                            Página {pageInfo.number + 1} de {pageInfo.totalPages} · {pageInfo.totalElements} clientes
                        </span>
                        <div className={styles.pagerButtons}>
                            <button
                                type="button"
                                className={styles.pagerButton}
                                disabled={loading || pageInfo.number === 0}
                                onClick={() => setPage(pageInfo.number - 1)}
                            >
                                Anterior
                            </button>
                            <button
                                type="button"
                                className={styles.pagerButton}
                                disabled={loading || pageInfo.number + 1 >= pageInfo.totalPages}
                                onClick={() => setPage(pageInfo.number + 1)}
                            >
                                Siguiente
                            </button>
                        </div>
                    </div>
                )}
            </section>

            {dialog?.type === 'create' && (
                <UserFormDialog onClose={closeDialog} onSaved={handleSaved} />
            )}

            {dialog?.type === 'edit' && (
                <UserFormDialog user={dialog.user} onClose={closeDialog} onSaved={handleSaved} />
            )}

            {dialog?.type === 'deactivate' && (
                <ConfirmDialog
                    title="Desactivar cuenta"
                    subtitle={dialog.user.name}
                    message="No podrá iniciar sesión y su sesión actual se cerrará. Puedes activar la cuenta de nuevo cuando quieras."
                    confirmLabel="Desactivar"
                    onConfirm={() => handleDeactivate(dialog.user)}
                    onClose={closeDialog}
                />
            )}

            {dialog?.type === 'delete' && (
                <ConfirmDialog
                    danger
                    title="Eliminar cuenta"
                    subtitle={dialog.user.name}
                    message="Se perderán su nombre, correo y contraseña, y se borrarán sus seguimientos y avisos. Se conservan sus pagos, suscripciones y calificaciones sin identificarla. Esta acción no se puede deshacer."
                    confirmLabel="Eliminar cuenta"
                    onConfirm={() => handleDelete(dialog.user)}
                    onClose={closeDialog}
                />
            )}

            {dialog?.type === 'history' && (
                <UserHistoryDialog user={dialog.user} onClose={closeDialog} />
            )}
        </div>
    );
}