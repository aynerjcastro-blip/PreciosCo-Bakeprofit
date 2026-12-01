import { useEffect, useRef } from 'react';
import { createPortal } from 'react-dom';
import { CloseIcon } from '@/components/ui/icons/ChatIcons';
import styles from './ImageLightbox.module.css';

/**
 * Vista grande de la foto de un producto. Diálogo modal accesible: el foco va al botón de cerrar, se
 * mantiene dentro del diálogo, Escape o un clic fuera de la imagen lo cierran y, al cerrar, el foco
 * vuelve al botón que lo abrió. Se monta en <body> para quedar por encima de la tabla.
 *
 * @param {{ src: string, alt: string, onClose: () => void }} props `alt` es el nombre del producto
 */
export default function ImageLightbox({ src, alt, onClose }) {
    const closeRef = useRef(null);

    useEffect(() => {
        const opener = document.activeElement;
        closeRef.current?.focus();
        const previousOverflow = document.body.style.overflow;
        document.body.style.overflow = 'hidden';

        const onKey = (event) => {
            if (event.key === 'Escape') {
                event.preventDefault();
                onClose();
            } else if (event.key === 'Tab') {
                // Un solo control enfocable: el foco se queda en «Cerrar»
                event.preventDefault();
                closeRef.current?.focus();
            }
        };
        document.addEventListener('keydown', onKey);
        return () => {
            document.removeEventListener('keydown', onKey);
            document.body.style.overflow = previousOverflow;
            if (opener instanceof HTMLElement) opener.focus();
        };
    }, [onClose]);

    return createPortal(
        <div className={styles.backdrop} onClick={onClose}>
            <div
                className={styles.dialog}
                role="dialog"
                aria-modal="true"
                aria-label={`Imagen de ${alt}`}
                onClick={(event) => event.stopPropagation()}
            >
                <button ref={closeRef} type="button" className={styles.close} onClick={onClose} aria-label="Cerrar imagen">
                    <CloseIcon size={20} />
                </button>
                <div className={styles.frame}>
                    <img src={src} alt={alt} referrerPolicy="no-referrer" />
                </div>
                <p className={styles.caption}>{alt}</p>
            </div>
        </div>,
        document.body,
    );
}
