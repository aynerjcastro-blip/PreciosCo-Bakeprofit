import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { listCatalog } from '@/api/admin';
import { BadgeIcon, LayersIcon, StoreIcon, TagIcon } from '@/components/admin/AdminIcons';
import styles from '@/components/admin/Admin.module.css';
import catalogStyles from '@/components/admin/catalog/AdminCatalog.module.css';
import {
    CATALOG_BY_SLUG,
    CATALOG_ENTITIES,
    CATALOG_ORDER,
} from '@/components/admin/catalog/catalogConfig';
import CatalogPanel from '@/components/admin/catalog/CatalogPanel';

const TAB_ICONS = { products: TagIcon, stores: StoreIcon, categories: LayersIcon, brands: BadgeIcon };
const integer = new Intl.NumberFormat('es-CO');

/** Total de registros de cada entidad (una petición mínima por entidad); se refresca al cambiar de pestaña. */
function useCatalogCounts(refreshKey) {
    const [counts, setCounts] = useState({});
    useEffect(() => {
        const controller = new AbortController();
        CATALOG_ORDER.forEach((key) => {
            listCatalog(key, { size: 1 }, controller.signal)
                .then((data) => setCounts((prev) => ({ ...prev, [key]: data.page?.totalElements ?? 0 })))
                .catch(() => {});
        });
        return () => controller.abort();
    }, [refreshKey]);
    return counts;
}

/**
 * Administración del catálogo (HT-26, RF43 y RF67): productos, tiendas, categorías y marcas, cada una en su
 * subpestaña (?tab=productos|tiendas|categorias|marcas). Es el mismo panel configurado por entidad; todo
 * cambio queda en el historial con su responsable y su fecha (RN-23). Va dentro de AdminRoute (rol ADMIN).
 */
export default function AdminCatalog() {
    const [searchParams, setSearchParams] = useSearchParams();
    const config = CATALOG_BY_SLUG[searchParams.get('tab')] ?? CATALOG_ENTITIES.products;
    const counts = useCatalogCounts(config.key);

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
                            {(() => { const Icon = TAB_ICONS[key]; return Icon ? <Icon size={17} /> : null; })()}
                            {entity.tab}
                            {counts[key] != null && (
                                <span className={catalogStyles.count} aria-label={`${integer.format(counts[key])} en total`}>
                                    {integer.format(counts[key])}
                                </span>
                            )}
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