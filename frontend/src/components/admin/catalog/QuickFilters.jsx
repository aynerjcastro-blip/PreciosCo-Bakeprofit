import catalogStyles from './AdminCatalog.module.css';
import { BrandMark, SectionIcon } from './CatalogVisuals';
import { brandLogo } from './brandLogos';

/** Secciones raíz que aparecen en las categorías hoja (las que tienen productos posibles). */
function sectionsFromLeaves(leaves) {
    const seen = new Map();
    leaves.forEach((leaf) => {
        if (leaf.parentId && !seen.has(leaf.parentId)) seen.set(leaf.parentId, { id: leaf.parentId, name: leaf.parentName });
    });
    return [...seen.values()].sort((a, b) => a.name.localeCompare(b.name, 'es'));
}

function Chip({ active, onClick, visual, label }) {
    return (
        <button
            type="button"
            className={`${catalogStyles.quickChip} ${active ? catalogStyles.quickChipActive : ''}`}
            aria-pressed={active}
            onClick={onClick}
        >
            {visual}
            {label}
        </button>
    );
}

/**
 * Accesos visuales al filtro (HT-26): las secciones con su ícono y, en productos, las marcas que tienen
 * logo. Son atajos de los mismos filtros de la barra (categoría/sección y marca): al pulsar uno activo
 * se quita. En categorías y marcas no hay atajos.
 */
export default function QuickFilters({ config, options, extra, onExtra }) {
    if (config.key === 'products') {
        const sections = sectionsFromLeaves(options.leaves ?? []);
        const brands = (options.brands ?? []).filter((brand) => brand.active && brandLogo(brand.name));
        if (sections.length === 0 && brands.length === 0) return null;

        return (
            <>
                {sections.length > 0 && (
                    <div className={catalogStyles.quick} role="group" aria-label="Filtrar productos por sección">
                        <span className={catalogStyles.quickLabel}>Secciones</span>
                        {sections.map((section) => {
                            const active = String(extra.categoryId ?? '') === String(section.id);
                            return (
                                <Chip
                                    key={section.id}
                                    active={active}
                                    onClick={() => onExtra('categoryId', active ? '' : String(section.id))}
                                    visual={<SectionIcon name={section.name} size="sm" />}
                                    label={section.name}
                                />
                            );
                        })}
                    </div>
                )}
                {brands.length > 0 && (
                    <div className={catalogStyles.quick} role="group" aria-label="Filtrar productos por marca">
                        <span className={catalogStyles.quickLabel}>Marcas</span>
                        {brands.map((brand) => {
                            const active = String(extra.brandId ?? '') === String(brand.id);
                            return (
                                <Chip
                                    key={brand.id}
                                    active={active}
                                    onClick={() => onExtra('brandId', active ? '' : String(brand.id))}
                                    visual={<BrandMark name={brand.name} size="sm" />}
                                    label={brand.name}
                                />
                            );
                        })}
                    </div>
                )}
            </>
        );
    }

    if (config.key === 'stores') {
        const sections = (options.sections ?? []).filter((section) => section.active);
        if (sections.length === 0) return null;
        return (
            <div className={catalogStyles.quick} role="group" aria-label="Filtrar tiendas por sección">
                <span className={catalogStyles.quickLabel}>Secciones</span>
                {sections.map((section) => {
                    const active = String(extra.sectionId ?? '') === String(section.id);
                    return (
                        <Chip
                            key={section.id}
                            active={active}
                            onClick={() => onExtra('sectionId', active ? '' : String(section.id))}
                            visual={<SectionIcon name={section.name} size="sm" />}
                            label={section.name}
                        />
                    );
                })}
            </div>
        );
    }

    return null;
}
