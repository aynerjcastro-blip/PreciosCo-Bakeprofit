import catalogStyles from './AdminCatalog.module.css';
import { SectionIcon } from './CatalogVisuals';

/** Secciones raíz que aparecen en las categorías hoja (las que tienen productos posibles). */
function sectionsFromLeaves(leaves) {
    const seen = new Map();
    leaves.forEach((leaf) => {
        if (leaf.parentId && !seen.has(leaf.parentId)) seen.set(leaf.parentId, { id: leaf.parentId, name: leaf.parentName });
    });
    return [...seen.values()].sort((a, b) => a.name.localeCompare(b.name, 'es'));
}

/**
 * Accesos visuales por sección (HT-26): cada sección con su ícono, como atajo del filtro de la barra
 * (categoría en productos, sección en tiendas). Al pulsar uno activo se quita. En categorías y marcas
 * no hay atajos.
 */
export default function QuickFilters({ config, options, extra, onExtra }) {
    let sections = [];
    let filterName = null;
    if (config.key === 'products') {
        sections = sectionsFromLeaves(options.leaves ?? []);
        filterName = 'categoryId';
    } else if (config.key === 'stores') {
        sections = (options.sections ?? []).filter((section) => section.active);
        filterName = 'sectionId';
    }
    if (!filterName || sections.length === 0) return null;

    return (
        <div className={catalogStyles.quick} role="group" aria-label={`Filtrar ${config.plural} por sección`}>
            {sections.map((section) => {
                const active = String(extra[filterName] ?? '') === String(section.id);
                return (
                    <button
                        key={section.id}
                        type="button"
                        className={`${catalogStyles.quickChip} ${active ? catalogStyles.quickChipActive : ''}`}
                        aria-pressed={active}
                        onClick={() => onExtra(filterName, active ? '' : String(section.id))}
                    >
                        <SectionIcon name={section.name} size="lg" />
                        {section.name}
                    </button>
                );
            })}
        </div>
    );
}
