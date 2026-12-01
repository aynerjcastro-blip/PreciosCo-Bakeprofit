import { useEffect, useState } from 'react';
import { getCatalogHistory } from '@/api/admin';
import styles from '@/components/admin/Admin.module.css';
import Dialog from '@/components/ui/Dialog/Dialog';
import catalogStyles from './AdminCatalog.module.css';

const ACTION_LABELS = {
    CREATE: 'Creación',
    UPDATE: 'Modificación',
    ACTIVATE: 'Activación',
    DEACTIVATE: 'Desactivación',
    DELETE: 'Eliminación',
};

const dateTime = new Intl.DateTimeFormat('es-CO', { dateStyle: 'medium', timeStyle: 'short' });

// El backend separa cada campo cambiado («nombre: «A» → «B»») con «; »
const detailLines = (details) => (details ? details.split('; ') : []);

/**
 * Historial de cambios de un registro del catálogo (RN-23): qué se cambió, con su valor anterior y el nuevo,
 * quién y cuándo, de lo más reciente a lo más antiguo.
 */
export default function CatalogHistoryDialog({ config, item, onClose }) {
    const [page, setPage] = useState(0);
    const [loaded, setLoaded] = useState({ pages: [], totalPages: 0, error: null });

    useEffect(() => {
        const controller = new AbortController();
        getCatalogHistory(config.key, item.id, { page }, controller.signal)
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
    }, [config.key, item.id, page]);

    const entries = loaded.pages.flat();
    const loading = !loaded.error && loaded.pages.length <= page;
    const hasMore = !loading && page + 1 < loaded.totalPages;

    return (
        <Dialog title="Historial" subtitle={item.name} onClose={onClose}>
            {loaded.error && (
                <div className={styles.formError} role="alert">{loaded.error.message}</div>
            )}

            {!loaded.error && !loading && entries.length === 0 && (
                <p className={styles.dialogText}>
                    Todavía no hay cambios registrados de este registro. Los cambios hechos antes de que
                    existiera el historial no aparecen.
                </p>
            )}

            {entries.length > 0 && (
                <ol className={styles.timeline}>
                    {entries.map((entry) => (
                        <li key={entry.id} className={styles.timelineItem}>
                            <div className={styles.timelineAction}>{ACTION_LABELS[entry.action] ?? entry.action}</div>
                            {detailLines(entry.details).map((line) => (
                                <div key={line} className={catalogStyles.timelineDetail}>{line}</div>
                            ))}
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