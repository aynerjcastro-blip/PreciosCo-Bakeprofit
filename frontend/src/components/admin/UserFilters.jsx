import styles from './Admin.module.css';
import filters from './UserFilters.module.css';
import { SearchIcon } from './AdminIcons';

/**
 * Filtros del listado de clientes: texto (nombre o correo), estado y plan.
 * Es un componente controlado: la pantalla guarda los valores y decide cuándo consultar.
 */
export default function UserFilters({ searchText, onSearchText, active, onActive, plan, onPlan }) {
    return (
        <div className={`${styles.filters} ${filters.bar}`} role="search">
            <div className={filters.search}>
                <SearchIcon size={18} />
                <input
                    type="search"
                    className={`${styles.control} ${filters.searchInput}`}
                    placeholder="Buscar por nombre o correo"
                    aria-label="Buscar por nombre o correo"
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

            <select
                className={styles.control}
                aria-label="Filtrar por plan"
                value={plan}
                onChange={(event) => onPlan(event.target.value)}
            >
                <option value="">Todos los planes</option>
                <option value="FREE">Gratuito</option>
                <option value="PREMIUM">Premium</option>
            </select>
        </div>
    );
}
