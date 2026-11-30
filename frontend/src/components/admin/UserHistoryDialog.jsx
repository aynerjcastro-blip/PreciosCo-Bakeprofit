import { useEffect, useState } from 'react';
import { getUserHistory } from '@/api/admin';
import Dialog from '@/components/ui/Dialog/Dialog';
import styles from './Admin.module.css';

const ACTION_LABELS = {
    CREATE: 'Cuenta creada',
    UPDATE: 'Datos editados',
    ACTIVATE: 'Cuenta activada',
    DEACTIVATE: 'Cuenta desactivada',
    DELETE: 'Cuenta eliminada',
};

// El historial guarda los nombres de los campos que cambiaron, nunca sus valores
const FIELD_LABELS = { name: 'nombre', email: 'correo' };

const dateTime = new Intl.DateTimeFormat('es-CO', { dateStyle: 'medium', timeStyle: 'short' });

function describe(entry) {
    const label = ACTION_LABELS[entry.action] ?? entry.action;
    if (entry.action === 'UPDATE' && entry.details) {
        const fields = entry.details.split(',').map((field) => FIELD_LABELS[field] ?? field).join(' y ');
        return `${label}: ${fields}`;
    }
    return label;
}

/**
 * Historial de acciones de los administradores sobre un cliente (RN-23 y RF48):
 * qué se hizo, quién y cuándo, de lo más reciente a lo más antiguo.
 */
export default function UserHistoryDialog({ user, onClose }) {
    const [page, setPage] = useState(0);
    const [loaded, setLoaded] = useState({ pages: [], totalPages: 0, error: null });

    useEffect(() => {
        const controller = new AbortController();
        getUserHistory(user.id, { page }, controller.signal)
            .then((data) => setLoaded((previous) => {
                // Se guarda por número de página: si la misma página llega dos veces, no se duplica
                const pages = [...previous.pages];
                pages[page] = data.content;
                return { pages, totalPages: data.page.totalPages, error: null };
            }))
            .catch((error) => {
                if (error.name !== 'AbortError') setLoaded((previous) => ({ ...previous, error }));
            });
        return () => controller.abort();
    }, [user.id, page]);

    const entries = loaded.pages.flat();
    const loading = !loaded.error && loaded.pages.length <= page;
    const hasMore = !loading && page + 1 < loaded.totalPages;

    return (
        <Dialog title="Historial" subtitle={user.name} onClose={onClose}>
            {loaded.error && (
                <div className={styles.formError} role="alert">{loaded.error.message}</div>
            )}

            {!loaded.error && !loading && entries.length === 0 && (
                <p className={styles.dialogText}>Todavía no hay acciones de administradores sobre esta cuenta.</p>
            )}

            {entries.length > 0 && (
                <ol className={styles.timeline}>
                    {entries.map((entry) => (
                        <li key={entry.id} className={styles.timelineItem}>
                            <div className={styles.timelineAction}>{describe(entry)}</div>
                            <div className={styles.timelineMeta}>
                                {entry.adminName ?? 'Administrador'} · {dateTime.format(new Date(entry.createdAt))}
                            </div>
                        </li>
                    ))}
                </ol>
            )}

            {loading && <p className={styles.dialogText} role="status">Cargando historial...</p>}

            <div className={styles.dialogActions}>
                {hasMore && (
                    <button type="button" className={styles.secondary} onClick={() => setPage((current) => current + 1)}>
                        Ver más
                    </button>
                )}
                <button type="button" className={styles.primary} onClick={onClose}>Cerrar</button>
            </div>
        </Dialog>
    );
}