import styles from '@/components/admin/Admin.module.css';
import catalogStyles from './AdminCatalog.module.css';
import { relationTexts } from './catalogConfig';

const dateFormat = new Intl.DateTimeFormat('es-CO', { dateStyle: 'medium' });

function formatDate(value) {
    return value ? dateFormat.format(new Date(value)) : '—';
}

/**
 * Tabla de una entidad del catálogo con sus acciones por fila: editar, historial, activar o desactivar, y
 * eliminar. Cada fila muestra de qué depende el registro (D6/D7): sin relaciones se puede eliminar.
 * Mientras una acción está en curso (`busyId`) los botones de esa fila se apagan.
 */
export default function CatalogTable({ config, items, busyId, onEdit, onHistory, onActivate, onDeactivate, onDelete }) {
    return (
        <div className={styles.tableWrap}>
            <table className={styles.table}>
                <thead>
                    <tr>
                        {config.columns.map((column) => (
                            <th key={column.header} scope="col">{column.header}</th>
                        ))}
                        <th scope="col">{config.key === 'brands' ? 'Productos' : 'En uso por'}</th>
                        <th scope="col">Estado</th>
                        <th scope="col">Registro</th>
                        <th scope="col">Acciones</th>
                    </tr>
                </thead>
                <tbody>
                    {items.map((item) => {
                        const busy = busyId === item.id;
                        const relations = relationTexts(config, item);
                        return (
                            <tr key={item.id}>
                                {config.columns.map((column) => (
                                    <td key={column.header} className={column.strong ? styles.name : undefined}>
                                        {column.text(item)}
                                        {column.sub && column.sub(item) && (
                                            <div className={catalogStyles.cellSub}>{column.sub(item)}</div>
                                        )}
                                    </td>
                                ))}
                                <td>
                                    {relations.length === 0 ? (
                                        <span className={catalogStyles.noRelations}>{config.noRelations}</span>
                                    ) : (
                                        <ul className={catalogStyles.chips}>
                                            {relations.map((text) => (
                                                <li key={text} className={catalogStyles.chip}>{text}</li>
                                            ))}
                                        </ul>
                                    )}
                                </td>
                                <td>
                                    <span className={`${styles.badge} ${item.active ? styles.badgeActive : styles.badgeInactive}`}>
                                        {item.active ? 'Activo' : 'Inactivo'}
                                    </span>
                                </td>
                                <td>{formatDate(item.registrationDate)}</td>
                                <td>
                                    <div className={styles.actions}>
                                        <button
                                            type="button"
                                            className={styles.rowAction}
                                            aria-label={`Editar ${item.name}`}
                                            disabled={busy}
                                            onClick={() => onEdit(item)}
                                        >
                                            Editar
                                        </button>
                                        <button
                                            type="button"
                                            className={styles.rowAction}
                                            aria-label={`Ver historial de ${item.name}`}
                                            disabled={busy}
                                            onClick={() => onHistory(item)}
                                        >
                                            Historial
                                        </button>
                                        {item.active ? (
                                            <button
                                                type="button"
                                                className={styles.rowAction}
                                                aria-label={`Desactivar ${item.name}`}
                                                disabled={busy}
                                                onClick={() => onDeactivate(item)}
                                            >
                                                Desactivar
                                            </button>
                                        ) : (
                                            <button
                                                type="button"
                                                className={styles.rowAction}
                                                aria-label={`Activar ${item.name}`}
                                                disabled={busy}
                                                onClick={() => onActivate(item)}
                                            >
                                                Activar
                                            </button>
                                        )}
                                        <button
                                            type="button"
                                            className={`${styles.rowAction} ${styles.rowActionDanger}`}
                                            aria-label={`Eliminar ${item.name}`}
                                            disabled={busy}
                                            onClick={() => onDelete(item)}
                                        >
                                            Eliminar
                                        </button>
                                    </div>
                                </td>
                            </tr>
                        );
                    })}
                </tbody>
            </table>
        </div>
    );
}