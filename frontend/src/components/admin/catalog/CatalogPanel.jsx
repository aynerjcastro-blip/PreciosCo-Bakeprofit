import { useEffect, useState } from 'react';
import {
    activateCatalogItem,
    deactivateCatalogItem,
    deleteCatalogItem,
} from '@/api/admin';
import styles from '@/components/admin/Admin.module.css';
import { useCatalogList, useCatalogOptions } from '@/hooks/useAdminCatalog';
import catalogStyles from './AdminCatalog.module.css';
import CatalogActionDialog from './CatalogActionDialog';
import CatalogFilters from './CatalogFilters';
import CatalogFormDialog from './CatalogFormDialog';
import CatalogHistoryDialog from './CatalogHistoryDialog';
import CatalogTable from './CatalogTable';

// Espera tras la última tecla antes de consultar, para no pedir una página por cada letra
const SEARCH_DEBOUNCE_MS = 350;

const NOTICE_CLASS = {
    success: styles.noticeSuccess,
    warning: styles.noticeWarning,
    error: styles.noticeError,
};

const CONFIRMED_ACTIONS = ['activate', 'deactivate', 'delete'];

function errorMessage(error) {
    if (error.status === 401) return 'Tu sesión expiró. Inicia sesión de nuevo.';
    if (error.status === 403) return 'No tienes permiso para administrar el catálogo.';
    return error.message;
}

/**
 * Panel de una entidad del catálogo (HT-26, D8): lista con filtros y las acciones de crear, editar, activar,
 * desactivar, eliminar y ver historial. Es el mismo patrón para productos, tiendas, categorías y marcas;
 * lo que cambia entre ellas viene de `config` (catalogConfig).
 */
export default function CatalogPanel({ config }) {
    const [searchText, setSearchText] = useState('');
    const [q, setQ] = useState('');
    const [active, setActive] = useState('');
    const [extra, setExtra] = useState({});
    const [page, setPage] = useState(0);
    // Sube cada vez que algo cambia en el servidor para volver a pedir la lista y las opciones
    const [reloadKey, setReloadKey] = useState(0);
    // Diálogo abierto: { type: 'create' | 'edit' | 'activate' | 'deactivate' | 'delete' | 'history', item? }
    const [dialog, setDialog] = useState(null);
    const [notice, setNotice] = useState(null);
    const [busyId, setBusyId] = useState(null);

    const { data, error, loading } = useCatalogList(config.key, { q, active, ...extra }, page, reloadKey);
    const { options } = useCatalogOptions(config.needs, reloadKey);
    const items = data?.content ?? null;
    const pageInfo = data?.page;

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

    const sentence = (item, outcome) => `${config.labels.article} ${config.singular} «${item.name}» ${outcome}.`;

    const handleActive = (value) => {
        setActive(value);
        setPage(0);
    };

    const handleExtra = (name, value) => {
        setExtra((current) => ({ ...current, [name]: value }));
        setPage(0);
    };

    // Lanza el error: los diálogos de confirmación lo muestran y siguen abiertos
    const runAction = async (action, item) => {
        if (action === 'activate') await activateCatalogItem(config.key, item.id);
        else if (action === 'deactivate') await deactivateCatalogItem(config.key, item.id);
        else await deleteCatalogItem(config.key, item.id);
        setNotice({ kind: 'success', text: sentence(item, config.labels[action]) });
        reload();
    };

    const confirmAction = async (action, item) => {
        await runAction(action, item);
        setDialog(null);
    };

    // Activar sin confirmación: solo en las entidades que no arrastran nada en bloque
    const handleActivate = async (item) => {
        if (config.confirmActivate) {
            setDialog({ type: 'activate', item });
            return;
        }
        setBusyId(item.id);
        setNotice(null);
        try {
            await runAction('activate', item);
        } catch (err) {
            setNotice({ kind: 'error', text: errorMessage(err) });
        } finally {
            setBusyId(null);
        }
    };

    const handleSaved = (result) => {
        setDialog(null);
        setNotice({ kind: 'success', text: sentence(result.item, config.labels[result.kind]) });
        // Los registros nuevos salen primero en la lista
        if (result.kind === 'created') setPage(0);
        reload();
    };

    return (
        <>
            <div className={catalogStyles.toolbar}>
                <p className={styles.subtitle}>{config.description}</p>
                <button type="button" className={styles.primary} onClick={() => setDialog({ type: 'create' })}>
                    {config.newLabel}
                </button>
            </div>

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

            <CatalogFilters
                config={config}
                searchText={searchText}
                onSearchText={setSearchText}
                active={active}
                onActive={handleActive}
                extra={extra}
                onExtra={handleExtra}
                options={options}
            />

            <section className={styles.card} aria-label={`Lista de ${config.plural}`}>
                {loading && <div className={styles.loadingBar} role="progressbar" aria-label={`Cargando ${config.plural}`} />}

                {error ? (
                    <p className={`${styles.state} ${styles.stateError}`} role="alert">{errorMessage(error)}</p>
                ) : items === null ? (
                    <p className={styles.state}>Cargando {config.plural}...</p>
                ) : items.length === 0 ? (
                    <div className={styles.state}>
                        <p>
                            {page > 0
                                ? `Esta página ya no tiene ${config.plural}.`
                                : `No hay ${config.plural} que coincidan con la búsqueda.`}
                        </p>
                        {page > 0 && (
                            <button type="button" className={styles.secondary} onClick={() => setPage(0)}>
                                Volver a la primera página
                            </button>
                        )}
                    </div>
                ) : (
                    <CatalogTable
                        config={config}
                        items={items}
                        busyId={busyId}
                        onEdit={(item) => setDialog({ type: 'edit', item })}
                        onHistory={(item) => setDialog({ type: 'history', item })}
                        onActivate={handleActivate}
                        onDeactivate={(item) => setDialog({ type: 'deactivate', item })}
                        onDelete={(item) => setDialog({ type: 'delete', item })}
                    />
                )}

                {pageInfo && pageInfo.totalPages > 0 && (
                    <div className={styles.pager}>
                        <span>
                            Página {pageInfo.number + 1} de {pageInfo.totalPages} · {pageInfo.totalElements} {config.plural}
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
                <CatalogFormDialog config={config} options={options} onClose={closeDialog} onSaved={handleSaved} />
            )}

            {dialog?.type === 'edit' && (
                <CatalogFormDialog
                    config={config}
                    item={dialog.item}
                    options={options}
                    onClose={closeDialog}
                    onSaved={handleSaved}
                />
            )}

            {CONFIRMED_ACTIONS.includes(dialog?.type) && (
                <CatalogActionDialog
                    config={config}
                    action={dialog.type}
                    item={dialog.item}
                    onConfirm={() => confirmAction(dialog.type, dialog.item)}
                    onClose={closeDialog}
                />
            )}

            {dialog?.type === 'history' && (
                <CatalogHistoryDialog config={config} item={dialog.item} onClose={closeDialog} />
            )}
        </>
    );
}