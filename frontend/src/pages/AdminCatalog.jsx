import { useSearchParams } from 'react-router-dom';
import styles from '@/components/admin/Admin.module.css';
import catalogStyles from '@/components/admin/catalog/AdminCatalog.module.css';
import {
    CATALOG_BY_SLUG,
    CATALOG_ENTITIES,
    CATALOG_ORDER,
} from '@/components/admin/catalog/catalogConfig';
import CatalogPanel from '@/components/admin/catalog/CatalogPanel';

/**
 * Administración del catálogo (HT-26, RF43 y RF67): productos, tiendas, categorías y marcas, cada una en su
 * subpestaña (?tab=productos|tiendas|categorias|marcas). Es el mismo panel configurado por entidad; todo
 * cambio queda en el historial con su responsable y su fecha (RN-23). Va dentro de AdminRoute (rol ADMIN).
 */
export default function AdminCatalog() {
    const [searchParams, setSearchParams] = useSearchParams();
    const config = CATALOG_BY_SLUG[searchParams.get('tab')] ?? CATALOG_ENTITIES.products;

    return (
        <div className={styles.page}>
            <header className={styles.header}>
                <div>
                    <h1 className={styles.title}>Catálogo</h1>
                    <p className={styles.subtitle}>
                        Administra productos, tiendas, categorías y marcas. Todo cambio queda en el historial
                        con su responsable y su fecha.
                    </p>
                </div>
            </header>

            <div className={catalogStyles.subTabs} role="tablist" aria-label="Entidades del catálogo">
                {CATALOG_ORDER.map((key) => {
                    const entity = CATALOG_ENTITIES[key];
                    const selected = entity.key === config.key;
                    return (
                        <button
                            key={key}
                            type="button"
                            role="tab"
                            id={`catalog-tab-${entity.slug}`}
                            aria-selected={selected}
                            aria-controls="catalog-panel"
                            className={`${catalogStyles.subTab} ${selected ? catalogStyles.subTabActive : ''}`}
                            onClick={() => setSearchParams({ tab: entity.slug })}
                        >
                            {entity.tab}
                        </button>
                    );
                })}
            </div>

            <div id="catalog-panel" role="tabpanel" aria-labelledby={`catalog-tab-${config.slug}`}>
                {/* key: al cambiar de pestaña el panel empieza limpio (filtros, página y diálogos) */}
                <CatalogPanel key={config.key} config={config} />
            </div>
        </div>
    );
}