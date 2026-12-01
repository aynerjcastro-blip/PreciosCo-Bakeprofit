import ConfirmDialog from '@/components/admin/ConfirmDialog';
import { useCatalogItem } from '@/hooks/useAdminCatalog';
import catalogStyles from './AdminCatalog.module.css';
import { relationTexts } from './catalogConfig';

const ACTIONS = {
    activate: { verb: 'Activar', danger: false },
    deactivate: { verb: 'Desactivar', danger: false },
    delete: { verb: 'Eliminar', danger: true },
};

/**
 * Lo que el administrador debe saber antes de confirmar (HT-26, D6), a partir del detalle del registro:
 * al eliminar, qué lo usa hoy (si algo lo usa, no se puede eliminar); al activar o desactivar una categoría,
 * cuántas hijas, productos y tiendas se actualizan en bloque.
 */
function impactOf(config, action, detail) {
    if (!detail) return null;

    if (action === 'delete') {
        const lines = relationTexts(config, detail);
        if (lines.length === 0) return null;
        return {
            title: 'Hoy tiene asociados:',
            lines,
            note: `No se puede eliminar mientras esté en uso. Puedes desactivar${config.labels.pronoun} en su lugar.`,
            blocked: true,
        };
    }

    if (config.key === 'categories') {
        const lines = (detail.cascade ?? []).filter((relation) => relation.total > 0).map((relation) => relation.description);
        if (lines.length === 0 && !detail.cascadeWarning) return null;
        return {
            title: action === 'activate' ? 'Se activarán en bloque:' : 'Se desactivarán en bloque:',
            lines,
            note: detail.cascadeWarning ?? null,
            blocked: false,
        };
    }

    return null;
}

/**
 * Confirmación de activar, desactivar o eliminar un registro del catálogo. Consulta su detalle para mostrar
 * de qué depende antes de confirmar. Si el detalle no carga se puede confirmar igual: el backend valida.
 *
 * @param {object} config - configuración de la entidad
 * @param {'activate'|'deactivate'|'delete'} action
 * @param {object} item - registro de la fila
 * @param {function} onConfirm - asíncrona: si falla, ConfirmDialog muestra el mensaje y sigue abierto
 * @param {function} onClose
 */
export default function CatalogActionDialog({ config, action, item, onConfirm, onClose }) {
    const { item: detail, error, loading } = useCatalogItem(config.key, item.id);
    const { verb, danger } = ACTIONS[action];
    const impact = impactOf(config, action, detail);

    return (
        <ConfirmDialog
            danger={danger}
            title={`${verb} ${config.singular}`}
            subtitle={item.name}
            message={config.messages[action]}
            confirmLabel={`${verb} ${config.singular}`}
            confirmDisabled={loading || Boolean(impact?.blocked)}
            onConfirm={onConfirm}
            onClose={onClose}
        >
            {loading && <p className={catalogStyles.impactState} role="status">Revisando de qué depende...</p>}
            {error && (
                <p className={catalogStyles.impactState}>
                    No pudimos revisar de qué depende: {error.message}
                </p>
            )}
            {impact && (
                <div className={catalogStyles.impact}>
                    {impact.lines.length > 0 && (
                        <>
                            <strong>{impact.title}</strong>
                            <ul className={catalogStyles.impactList}>
                                {impact.lines.map((line) => <li key={line}>{line}</li>)}
                            </ul>
                        </>
                    )}
                    {impact.note && <p className={catalogStyles.impactNote}>{impact.note}</p>}
                </div>
            )}
        </ConfirmDialog>
    );
}