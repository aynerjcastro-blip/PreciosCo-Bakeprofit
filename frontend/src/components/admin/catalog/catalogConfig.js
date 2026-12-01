/*
 * Configuración de las cuatro entidades del catálogo (HT-26, D8). La pantalla es un solo patrón (tabla,
 * filtros, formulario, confirmación e historial) y esto es lo único que cambia entre productos, tiendas,
 * categorías y marcas: columnas, filtros, campos del formulario y textos.
 *
 * Los valores de los formularios son siempre texto (así los maneja un <input>); `toBody` los convierte
 * a lo que espera el backend.
 */

const byLabel = (a, b) => a.label.localeCompare(b.label, 'es');

/** "a", "a y b", "a, b y c". */
export function joinList(items) {
    if (items.length <= 1) return items.join('');
    return `${items.slice(0, -1).join(', ')} y ${items[items.length - 1]}`;
}

/** Lo que usa o referencia un registro, en texto ("3 productos"); vacío si no tiene nada. */
export function relationTexts(config, item) {
    if (config.key === 'brands') {
        const total = item.productCount ?? 0;
        return total > 0 ? [`${total} ${total === 1 ? 'producto' : 'productos'}`] : [];
    }
    return (item.relations ?? []).filter((relation) => relation.total > 0).map((relation) => relation.description);
}

const same = (a, b) => String(a) === String(b);

// ---------- Opciones de los selects: planas ({value, label}) o en grupos ({label, options}) ----------

/** Secciones raíz activas; la actual del registro se conserva aunque esté inactiva. */
function sectionOptions(sections, currentId) {
    return sections
        .filter((section) => section.active || same(section.id, currentId))
        .map((section) => ({
            value: String(section.id),
            label: section.active ? section.name : `${section.name} (inactiva)`,
        }));
}

/** Categorías hoja activas agrupadas por sección; la actual del producto se conserva aunque esté inactiva. */
function leafGroups(leaves, currentId) {
    const groups = new Map();
    leaves
        .filter((leaf) => leaf.active || same(leaf.id, currentId))
        .forEach((leaf) => {
            const label = leaf.parentName ?? 'Sin sección';
            if (!groups.has(label)) groups.set(label, []);
            groups.get(label).push({
                value: String(leaf.id),
                label: leaf.active ? leaf.name : `${leaf.name} (inactiva)`,
            });
        });
    return [...groups.entries()]
        .map(([label, options]) => ({ label, options }))
        .sort(byLabel);
}

/** Filtro de productos por categoría: cada sección ofrece «toda la sección» y luego sus hojas. */
function categoryFilterGroups({ leaves }) {
    const groups = new Map();
    leaves.forEach((leaf) => {
        if (!groups.has(leaf.parentId)) groups.set(leaf.parentId, { label: leaf.parentName, sectionId: leaf.parentId, options: [] });
        groups.get(leaf.parentId).options.push({ value: String(leaf.id), label: leaf.name });
    });
    return [...groups.values()]
        .sort(byLabel)
        .map((group) => ({
            label: group.label,
            options: [{ value: String(group.sectionId), label: `Toda la sección ${group.label}` }, ...group.options],
        }));
}

/** Marcas activas por nombre; la actual del producto se conserva aunque esté inactiva o aún no haya cargado. */
function brandOptions(brands, currentName) {
    const options = brands
        .filter((brand) => brand.active || brand.name === currentName)
        .map((brand) => ({ value: brand.name, label: brand.active ? brand.name : `${brand.name} (inactiva)` }));
    if (currentName && !options.some((option) => option.value === currentName)) {
        options.unshift({ value: currentName, label: currentName });
    }
    return options;
}

const LEVEL_OPTIONS = [
    { value: 'ROOT', label: 'Secciones raíz' },
    { value: 'LEAF', label: 'Categorías hoja' },
];

const UNIT_BASE_OPTIONS = [
    { value: 'G', label: 'Gramos (G)' },
    { value: 'ML', label: 'Mililitros (ML)' },
    { value: 'UN', label: 'Unidades (UN)' },
];

// ---------- Las cuatro entidades ----------

const PRODUCTS = {
    key: 'products',
    slug: 'productos',
    tab: 'Productos',
    plural: 'productos',
    singular: 'producto',
    // Sin `newLabel`: los productos llegan del scraper; crearlos a mano está fuera del alcance
    description: 'Productos del catálogo con su categoría, marca e identidad.',
    needs: { leaves: true, brands: true },
    noRelations: 'Sin relaciones',
    confirmActivate: false,
    labels: {
        article: 'El',
        created: 'fue creado',
        updated: 'fue actualizado',
        activate: 'quedó activo',
        deactivate: 'quedó inactivo',
        delete: 'fue eliminado',
        pronoun: 'lo',
    },
    messages: {
        activate: 'Volverá a mostrarse a los clientes.',
        deactivate: 'Dejará de mostrarse a los clientes. Puedes activarlo de nuevo cuando quieras.',
        delete: 'Se eliminará de forma definitiva y no se podrá deshacer. Solo se puede eliminar si nada lo usa; '
            + 'si algo lo usa, te diremos qué y podrás desactivarlo en su lugar. El historial se conserva.',
    },
    filters: [
        { name: 'categoryId', label: 'Filtrar por categoría', allLabel: 'Todas las categorías', getOptions: categoryFilterGroups },
        {
            name: 'brandId',
            label: 'Filtrar por marca',
            allLabel: 'Todas las marcas',
            getOptions: ({ brands }) => brands.map((brand) => ({
                value: String(brand.id),
                label: brand.active ? brand.name : `${brand.name} (inactiva)`,
            })),
        },
    ],
    columns: [
        { header: 'Producto', text: (item) => item.name, sub: (item) => item.unit, strong: true },
        { header: 'Categoría', text: (item) => item.categoryName },
        { header: 'Marca', text: (item) => item.brandName ?? '—' },
    ],
    fields: [
        { name: 'name', label: 'Nombre', kind: 'text', required: true },
        { name: 'unit', label: 'Presentación', kind: 'text', required: true, hint: 'Por ejemplo: 1 L, 500 g o x5.' },
        {
            name: 'idCategory',
            label: 'Categoría',
            kind: 'select',
            required: true,
            emptyLabel: 'Selecciona una categoría',
            getOptions: ({ options, item }) => leafGroups(options.leaves, item?.categoryId),
        },
        {
            name: 'brandName',
            label: 'Marca',
            kind: 'select',
            emptyLabel: 'Sin marca',
            getOptions: ({ options, item }) => brandOptions(options.brands, item?.brandName),
            hint: ({ item }) => (item
                ? 'Si dejas vacíos marca, EAN, contenido neto y referencia, el producto conserva la identidad que ya tiene.'
                : 'Elige una marca existente. Si no está, créala antes en la pestaña Marcas.'),
        },
        {
            name: 'ean',
            label: 'EAN (código de barras)',
            kind: 'text',
            maxLength: 14,
            inputMode: 'numeric',
            hint: '8, 12, 13 o 14 dígitos.',
        },
        {
            name: 'netContent',
            label: 'Contenido neto',
            kind: 'number',
            row: 'content',
            step: 'any',
            min: 0,
            hint: 'Va siempre junto con su unidad base.',
        },
        {
            name: 'unitBase',
            label: 'Unidad base',
            kind: 'select',
            row: 'content',
            emptyLabel: 'Sin unidad',
            getOptions: () => UNIT_BASE_OPTIONS,
        },
        {
            name: 'manufacturerRef',
            label: 'Referencia del fabricante',
            kind: 'text',
            hint: 'Para repuestos. Exige que el producto tenga marca.',
        },
    ],
    initialValues: (item) => ({
        name: item?.name ?? '',
        unit: item?.unit ?? '',
        idCategory: item ? String(item.categoryId) : '',
        brandName: item?.brandName ?? '',
        ean: item?.ean ?? '',
        netContent: item?.netContent == null ? '' : String(item.netContent),
        unitBase: item?.unitBase ?? '',
        manufacturerRef: item?.manufacturerRef ?? '',
    }),
    toBody: (values) => ({
        name: values.name.trim(),
        unit: values.unit.trim(),
        idCategory: Number(values.idCategory),
        brandName: values.brandName || null,
        ean: values.ean.trim() || null,
        netContent: values.netContent.trim() === '' ? null : Number(values.netContent),
        unitBase: values.unitBase || null,
        manufacturerRef: values.manufacturerRef.trim() || null,
    }),
};

const STORES = {
    key: 'stores',
    slug: 'tiendas',
    tab: 'Tiendas',
    plural: 'tiendas',
    singular: 'tienda',
    newLabel: 'Nueva tienda',
    description: 'Tiendas y supermercados, cada una dentro de una sección raíz.',
    needs: { sections: true },
    noRelations: 'Sin relaciones',
    confirmActivate: false,
    labels: {
        article: 'La',
        created: 'fue creada',
        updated: 'fue actualizada',
        activate: 'quedó activa',
        deactivate: 'quedó inactiva',
        delete: 'fue eliminada',
        pronoun: 'la',
    },
    messages: {
        activate: 'Volverá a mostrarse a los clientes. Su sección raíz debe estar activa.',
        deactivate: 'Dejará de mostrarse a los clientes. Puedes activarla de nuevo cuando quieras.',
        delete: 'Se eliminará de forma definitiva y no se podrá deshacer. Solo se puede eliminar si nada la usa; '
            + 'si algo la usa, te diremos qué y podrás desactivarla en su lugar. El historial se conserva.',
    },
    filters: [
        {
            name: 'sectionId',
            label: 'Filtrar por sección',
            allLabel: 'Todas las secciones',
            getOptions: ({ sections }) => sections.map((section) => ({ value: String(section.id), label: section.name })),
        },
    ],
    columns: [
        { header: 'Tienda', text: (item) => item.name, strong: true },
        { header: 'Sección', text: (item) => item.categoryName },
    ],
    fields: [
        { name: 'name', label: 'Nombre', kind: 'text', required: true },
        {
            name: 'categoryId',
            label: 'Sección raíz',
            kind: 'select',
            required: true,
            emptyLabel: 'Selecciona una sección',
            getOptions: ({ options, item }) => sectionOptions(options.sections, item?.categoryId),
        },
    ],
    initialValues: (item) => ({
        name: item?.name ?? '',
        categoryId: item ? String(item.categoryId) : '',
    }),
    toBody: (values) => ({
        name: values.name.trim(),
        categoryId: Number(values.categoryId),
    }),
};

const CATEGORIES = {
    key: 'categories',
    slug: 'categorias',
    tab: 'Categorías',
    plural: 'categorías',
    singular: 'categoría',
    newLabel: 'Nueva categoría',
    description: 'Secciones raíz y categorías hoja (dos niveles).',
    needs: { sections: true },
    noRelations: 'Sin relaciones',
    // Activar o desactivar una sección raíz arrastra en bloque sus hijas, tiendas y productos
    confirmActivate: true,
    labels: {
        article: 'La',
        created: 'fue creada',
        updated: 'fue actualizada',
        activate: 'quedó activa',
        deactivate: 'quedó inactiva',
        delete: 'fue eliminada',
        pronoun: 'la',
    },
    messages: {
        activate: 'Volverá a mostrarse a los clientes.',
        deactivate: 'Dejará de mostrarse a los clientes. Puedes activarla de nuevo cuando quieras.',
        delete: 'Se eliminará de forma definitiva y no se podrá deshacer. Solo se puede eliminar si nada la usa; '
            + 'si algo la usa, te diremos qué y podrás desactivarla en su lugar. El historial se conserva.',
    },
    filters: [
        { name: 'level', label: 'Filtrar por nivel', allLabel: 'Todos los niveles', getOptions: () => LEVEL_OPTIONS },
    ],
    columns: [
        { header: 'Categoría', text: (item) => item.name, strong: true },
        { header: 'Nivel', text: (item) => (item.parentName ? `Hoja de ${item.parentName}` : 'Sección raíz') },
    ],
    fields: [
        { name: 'name', label: 'Nombre', kind: 'text', required: true },
        {
            name: 'parentId',
            label: 'Sección raíz',
            kind: 'select',
            emptyLabel: 'Ninguna: será una sección raíz',
            // Una sección raíz no tiene padre: el campo solo se puede cambiar en una hoja o al crear
            disabled: ({ item }) => Boolean(item) && !item.parentId,
            getOptions: ({ options, item }) => sectionOptions(options.sections, item?.parentId),
            hint: ({ item }) => {
                if (!item) return 'Déjalo vacío para crear una sección raíz; elige una sección para crear una categoría hoja dentro de ella.';
                return item.parentId
                    ? 'Cambiarla mueve la categoría a otra sección.'
                    : 'Una sección raíz no tiene sección padre.';
            },
        },
    ],
    initialValues: (item) => ({
        name: item?.name ?? '',
        parentId: item?.parentId ? String(item.parentId) : '',
    }),
    toBody: (values) => ({
        name: values.name.trim(),
        parentId: values.parentId ? Number(values.parentId) : null,
    }),
};

const BRANDS = {
    key: 'brands',
    slug: 'marcas',
    tab: 'Marcas',
    plural: 'marcas',
    singular: 'marca',
    newLabel: 'Nueva marca',
    description: 'Marcas de los productos. Desactivar una no oculta sus productos.',
    needs: {},
    noRelations: 'Sin productos',
    confirmActivate: false,
    labels: {
        article: 'La',
        created: 'fue creada',
        updated: 'fue renombrada',
        activate: 'quedó activa',
        deactivate: 'quedó inactiva',
        delete: 'fue eliminada',
        pronoun: 'la',
    },
    messages: {
        activate: 'Volverá a poder asignarse a productos desde el panel.',
        deactivate: 'No oculta sus productos: solo impide asignarla a productos nuevos o editados desde el panel.',
        delete: 'Se eliminará de forma definitiva y no se podrá deshacer. Solo se puede eliminar si ningún producto '
            + 'la usa; si alguno la usa, te diremos cuántos y podrás desactivarla en su lugar. El historial se conserva.',
    },
    filters: [],
    columns: [
        { header: 'Marca', text: (item) => item.name, strong: true },
    ],
    fields: [
        { name: 'name', label: 'Nombre', kind: 'text', maxLength: 100, required: true },
    ],
    initialValues: (item) => ({ name: item?.name ?? '' }),
    toBody: (values) => ({ name: values.name.trim() }),
};

export const CATALOG_ENTITIES = {
    products: PRODUCTS,
    stores: STORES,
    categories: CATEGORIES,
    brands: BRANDS,
};

/** Orden de las subpestañas. */
export const CATALOG_ORDER = ['products', 'stores', 'categories', 'brands'];

/** Entidad por el texto que viaja en la dirección (?tab=productos). */
export const CATALOG_BY_SLUG = Object.fromEntries(
    Object.values(CATALOG_ENTITIES).map((config) => [config.slug, config]),
);