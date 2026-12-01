import { useState } from 'react';
import StoreLogo from '@/pages/StoreLogo';
import { CartIcon, FaceIcon, GearIcon, PillIcon } from '@/components/ui/icons/Sectoricons';
import { TagIcon } from '@/components/admin/AdminIcons';
import styles from './CatalogVisuals.module.css';
import { brandLogo } from './brandLogos';

/*
 * Identidad visual de las filas del catálogo (HT-26): foto del producto, logo de la tienda, logo o
 * monograma de la marca e ícono de la sección. Todo es decorativo (el nombre está escrito al lado),
 * así que va con aria-hidden y alt vacío; si una imagen no carga, se muestra un reemplazo, nunca un
 * ícono roto.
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

/** Foto del producto (de la tienda con el precio vigente más bajo); sin foto, un ícono neutro. */
export function ProductThumb({ src }) {
    const [failed, setFailed] = useState(null);
    const show = src && failed !== src;
    return (
        <span className={styles.thumb} aria-hidden="true">
            {show ? (
                <img src={src} alt="" loading="lazy" decoding="async" referrerPolicy="no-referrer" onError={() => setFailed(src)} />
            ) : (
                <TagIcon size={20} />
            )}
        </span>
    );
}

/** Logo de la marca si existe; si no, monograma con color propio. */
export function BrandMark({ name, size = 'md' }) {
    const src = brandLogo(name);
    const [failed, setFailed] = useState(null);
    if (!name) return <span className={`${styles.mark} ${styles[size]} ${styles.none}`} aria-hidden="true">—</span>;
    return (
        <span className={`${styles.mark} ${styles[size]} ${src && failed !== src ? styles.logo : toneOf(name)}`} aria-hidden="true">
            {src && failed !== src
                ? <img src={src} alt="" loading="lazy" onError={() => setFailed(src)} />
                : initials(name)}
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
