import styles from '@/components/admin/Admin.module.css';
import RowMenu from '@/components/admin/RowMenu';
import { EditIcon, HistoryIcon, PowerIcon, TrashIcon } from '@/components/admin/AdminIcons';
import catalogStyles from './AdminCatalog.module.css';
import { relationTexts } from './catalogConfig';
import { BrandMark, ProductThumb, SectionIcon, StoreMark } from './CatalogVisuals';

const dateFormat = new Intl.DateTimeFormat('es-CO', { dateStyle: 'medium' });

function formatDate(value) {
    return value ? dateFormat.format(new Date(value)) : '—';
}

/** Nombre con su imagen a la izquierda y una línea de detalle debajo. */
function Identity({ visual, name, detail, muted }) {
    return (
        <div className={catalogStyles.identity}>
            {visual}
            <span className={catalogStyles.identityText}>
                <span className={`${catalogStyles.identityName} ${muted ? catalogStyles.muted : ''}`}>{name}</span>
                {detail && <span className={catalogStyles.identityDetail}>{detail}</span>}
            </span>
        </div>
    );
}

/** Etiqueta con ícono o logo: marca, sección. */
function Pill({ visual, text }) {
    return (
        <span className={catalogStyles.pill}>
            {visual}
            <span>{text}</span>
        </span>
    );
}

/**
 * Columnas propias de cada entidad, con su identidad visual. Las de estado, registro, relaciones y
 * acciones son comunes y van después.
 */
const COLUMNS = {
    products: [
        {
            header: 'Producto',
            cell: (item) => (
                <Identity
                    visual={<ProductThumb src={item.imageUrl} />}
                    name={item.name}
                    muted={!item.active}
                    detail={[item.unit, item.ean && `EAN ${item.ean}`, item.requiresPrescription && 'Fórmula médica']
                        .filter(Boolean).join(' · ')}
                />
            ),
        },
        { header: 'Categoría', cell: (item) => <span className={catalogStyles.tag}>{item.categoryName}</span> },
        {
            header: 'Marca',
            cell: (item) => (item.brandName
                ? <Pill visual={<BrandMark name={item.brandName} size="sm" />} text={item.brandName} />
                : <span className={catalogStyles.noRelations}>Sin marca</span>),
        },
    ],
    stores: [
        {
            header: 'Tienda',
            cell: (item) => <Identity visual={<StoreMark name={item.name} />} name={item.name} muted={!item.active} />,
        },
        {
            header: 'Sección',
            cell: (item) => <Pill visual={<SectionIcon name={item.categoryName} size="sm" />} text={item.categoryName} />,
        },
    ],
    categories: [
        {
            header: 'Categoría',
            cell: (item) => (
                <Identity
                    visual={<SectionIcon name={item.parentName ?? item.name} size="lg" />}
                    name={item.name}
                    muted={!item.active}
                    detail={item.parentName ? `Dentro de ${item.parentName}` : 'Sección principal del sitio'}
                />
            ),
        },
        {
            header: 'Nivel',
            cell: (item) => (
                <span className={`${catalogStyles.level} ${item.parentName ? '' : catalogStyles.levelRoot}`}>
                    {item.parentName ? 'Categoría hoja' : 'Sección raíz'}
                </span>
            ),
        },
    ],
    brands: [
        {
            header: 'Marca',
            cell: (item) => <Identity visual={<BrandMark name={item.name} size="lg" />} name={item.name} muted={!item.active} />,
        },
    ],
};

/**
 * Tabla de una entidad del catálogo (HT-26). Cada fila muestra su imagen o logo, de qué depende el
 * registro (D6/D7: sin relaciones se puede eliminar), estado y fecha. Editar queda a la vista; historial,
 * activar o desactivar y eliminar van en el menú "⋯". Mientras una acción está en curso (`busyId`) la fila
 * se apaga.
 */
export default function CatalogTable({ config, items, busyId, onEdit, onHistory, onActivate, onDeactivate, onDelete }) {
    const columns = COLUMNS[config.key] ?? config.columns.map((c) => ({ header: c.header, cell: c.text }));

    return (
        <div className={styles.tableWrap}>
            <table className={`${styles.table} ${catalogStyles.table}`}>
                <caption className={styles.srOnly}>Lista de {config.plural}</caption>
                <thead>
                    <tr>
                        {columns.map((column) => <th key={column.header} scope="col">{column.header}</th>)}
                        <th scope="col">{config.key === 'brands' ? 'Productos' : 'En uso por'}</th>
                        <th scope="col">Estado</th>
                        <th scope="col">Registro</th>
                        <th scope="col"><span className={styles.srOnly}>Acciones</span></th>
                    </tr>
                </thead>
                <tbody>
                    {items.map((item) => {
                        const busy = busyId === item.id;
                        const relations = relationTexts(config, item);
                        return (
                            <tr key={item.id} className={busy ? catalogStyles.busy : undefined}>
                                {columns.map((column) => <td key={column.header}>{column.cell(item)}</td>)}
                                <td>
                                    {relations.length === 0 ? (
                                        <span className={catalogStyles.noRelations}>{config.noRelations}</span>
                                    ) : (
                                        <ul className={catalogStyles.chips}>
                                            {relations.map((text) => <li key={text} className={catalogStyles.chip}>{text}</li>)}
                                        </ul>
                                    )}
                                </td>
                                <td>
                                    <span className={`${styles.badge} ${item.active ? styles.badgeActive : styles.badgeInactive} ${catalogStyles.status}`}>
                                        <span className={`${catalogStyles.dot} ${item.active ? catalogStyles.dotOn : ''}`} aria-hidden="true" />
                                        {item.active ? 'Activo' : 'Inactivo'}
                                    </span>
                                </td>
                                <td className={catalogStyles.date}>{formatDate(item.registrationDate)}</td>
                                <td>
                                    <div className={catalogStyles.actions}>
                                        <button
                                            type="button"
                                            className={catalogStyles.editButton}
                                            aria-label={`Editar ${item.name}`}
                                            disabled={busy}
                                            onClick={() => onEdit(item)}
                                        >
                                            <EditIcon size={15} />
                                            <span>Editar</span>
                                        </button>
                                        <RowMenu
                                            label={`Más acciones para ${item.name}`}
                                            disabled={busy}
                                            items={[
                                                { label: 'Ver historial', icon: HistoryIcon, onSelect: () => onHistory(item) },
                                                item.active
                                                    ? { label: 'Desactivar', icon: PowerIcon, onSelect: () => onDeactivate(item) }
                                                    : { label: 'Activar', icon: PowerIcon, onSelect: () => onActivate(item) },
                                                { label: 'Eliminar', icon: TrashIcon, danger: true, onSelect: () => onDelete(item) },
                                            ]}
                                        />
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
