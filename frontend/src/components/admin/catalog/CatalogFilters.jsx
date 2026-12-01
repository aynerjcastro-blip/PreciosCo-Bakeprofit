import styles from '@/components/admin/Admin.module.css';
import catalogStyles from './AdminCatalog.module.css';
import OptionList from './OptionList';
import { SearchIcon } from '@/components/admin/AdminIcons';

/**
 * Filtros del listado del catálogo: texto del nombre, estado y los propios de cada entidad (nivel, sección,
 * categoría, marca). Es un componente controlado: la pantalla guarda los valores y decide cuándo consultar.
 */
export default function CatalogFilters({ config, searchText, onSearchText, active, onActive, extra, onExtra, options }) {
    return (
        <div className={catalogStyles.filters} role="search">
            <div className={catalogStyles.search}>
            <SearchIcon size={18} />
            <input
                type="search"
                className={`${styles.control} ${catalogStyles.searchInput}`}
                placeholder={`Buscar ${config.plural} por nombre`}
                aria-label={`Buscar ${config.plural} por nombre`}
                value={searchText}
                onChange={(event) => onSearchText(event.target.value)}
            />
            </div>

            <select
                className={styles.control}
                aria-label="Filtrar por estado"
                value={active}
                onChange={(event) => onActive(event.target.value)}
            >
                <option value="">Todos los estados</option>
                <option value="true">Activos</option>
                <option value="false">Inactivos</option>
            </select>

            {config.filters.map((filter) => (
                <select
                    key={filter.name}
                    className={styles.control}
                    aria-label={filter.label}
                    value={extra[filter.name] ?? ''}
                    onChange={(event) => onExtra(filter.name, event.target.value)}
                >
                    <option value="">{filter.allLabel}</option>
                    <OptionList items={filter.getOptions(options)} />
                </select>
            ))}
        </div>
    );
}