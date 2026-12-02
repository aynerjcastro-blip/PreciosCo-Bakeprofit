import { useState } from 'react';
import styles from './ProductImage.module.css';
import Icon from './Icon';
import { thumbnailUrl } from '@/utils/image-helper';

/**
 * Foto del producto tal como la publica la tienda. Se ENLAZA, no se copia ni se guarda
 * (DECISIONS.md: los términos de las tiendas protegen sus imágenes). Si no hay URL o la imagen
 * no carga, se muestra un marcador: nunca un ícono de imagen rota.
 * `referrerPolicy="no-referrer"` evita que la tienda bloquee la imagen por venir de otro sitio.
 *
 * `thumb` (px): pide a la tienda una miniatura de ese tamaño cuando su servidor lo permite
 * (VTEX). Conviene el doble del tamaño en pantalla, para que se vea nítida en pantallas de alta
 * densidad. Si la miniatura falla se intenta la foto original y, si también falla, el marcador.
 */
export default function ProductImage({ src, alt = '', className = '', thumb }) {
    // Cuántas URLs fallaron para ESTA foto: si el producto cambia, se vuelve a empezar
    const [failed, setFailed] = useState({ src: null, count: 0 });
    const attempts = failed.src === src ? failed.count : 0;

    const thumbnail = thumbnailUrl(src, thumb);
    const candidates = src ? [...new Set([thumbnail, src])] : [];
    const current = candidates[attempts];

    return (
        <span className={`${styles.frame} ${className}`}>
            {current ? (
                <img
                    key={current}
                    src={current}
                    alt={alt}
                    loading="lazy"
                    decoding="async"
                    referrerPolicy="no-referrer"
                    onError={() => setFailed({ src, count: attempts + 1 })}
                />
            ) : (
                <span className={styles.placeholder} aria-hidden="true"><Icon name="tag" size={40} /></span>
            )}
        </span>
    );
}
