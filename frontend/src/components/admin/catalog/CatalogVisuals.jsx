import { useState } from 'react';
import StoreLogo from '@/pages/StoreLogo';
import { CartIcon, FaceIcon, GearIcon, PillIcon } from '@/components/ui/icons/Sectoricons';
import { TagIcon } from '@/components/admin/AdminIcons';
import styles from './CatalogVisuals.module.css';
import ImageLightbox from './ImageLightbox';

/*
 * Identidad visual de las filas del catálogo (HT-26): foto del producto, logo de la tienda,
 * monograma de la marca e ícono de la sección. Lo decorativo va con aria-hidden (el nombre está
 * escrito al lado); si una imagen no carga, se muestra un reemplazo, nunca un ícono roto.
 */

function normalize(text) {
    return (text ?? '').normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
}

/** Tono estable a partir del texto (la misma marca siempre del mismo color). */
function toneOf(text) {
    let hash = 0;
    for (const char of normalize(text)) hash = (hash * 31 + char.charCodeAt(0)) >>> 0;
    return styles[`tone${hash % 6}`];
}

/** Iniciales de un nombre: «La Roche Posay» -> «LR», «Cerave» -> «CE». */
function initials(name) {
    const words = (name ?? '').trim().split(/\s+/).filter(Boolean);
    if (words.length >= 2) return (words[0][0] + words[1][0]).toUpperCase();
    return (words[0] ?? '?').slice(0, 2).toUpperCase();
}

/**
 * Foto del producto (de la tienda con el precio vigente más bajo). Con foto es un botón que abre la
 * vista grande; sin foto, o si no carga, es un ícono neutro sin acción.
 */
export function ProductThumb({ src, name }) {
    const [failed, setFailed] = useState(null);
    const [open, setOpen] = useState(false);
    const show = src && failed !== src;

    if (!show) {
        return (
            <span className={styles.thumb} aria-hidden="true">
                <TagIcon size={20} />
            </span>
        );
    }

    return (
        <>
            <button
                type="button"
                className={`${styles.thumb} ${styles.thumbButton}`}
                onClick={() => setOpen(true)}
                aria-label={`Ver imagen de ${name}`}
                title="Ver imagen en grande"
            >
                <img src={src} alt="" loading="lazy" decoding="async" referrerPolicy="no-referrer" onError={() => setFailed(src)} />
            </button>
            {open && <ImageLightbox src={src} alt={name} onClose={() => setOpen(false)} />}
        </>
    );
}

/**
 * Marcador de la marca: monograma con sus iniciales y un color propio. No se usan logos porque aún
 * no se obtienen los de todas las marcas.
 */
export function BrandMark({ name, size = 'md' }) {
    if (!name) return <span className={`${styles.mark} ${styles[size]} ${styles.none}`} aria-hidden="true">—</span>;
    return (
        <span className={`${styles.mark} ${styles[size]} ${toneOf(name)}`} aria-hidden="true">
            {initials(name)}
        </span>
    );
}

/** Ícono de la sección raíz (Supermercado, Droguería, Cuidado facial, Repuestos). */
export function SectionIcon({ name, size = 'md' }) {
    const key = normalize(name);
    const Icon = key.includes('drog') ? PillIcon
        : key.includes('facial') ? FaceIcon
            : key.includes('repuesto') ? GearIcon
                : key.includes('super') ? CartIcon
                    : null;
    return (
        <span className={`${styles.section} ${styles[size]}`} aria-hidden="true">
            {Icon ? <Icon /> : <TagIcon size={18} />}
        </span>
    );
}

/** Logo de la tienda (archivo oficial en public/assets/stores o iniciales). */
export function StoreMark({ name, size = 'md' }) {
    return <StoreLogo name={name} size={size} />;
}
