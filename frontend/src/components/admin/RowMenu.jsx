import { useEffect, useId, useRef, useState } from 'react';
import styles from './RowMenu.module.css';
import { MoreIcon } from './AdminIcons';

/**
 * Menú de acciones de una fila (botón "⋯"). Accesible por teclado según el patrón de menú de
 * WAI-ARIA: Enter/Espacio/↓ abre y enfoca la primera opción, ↑/↓ recorren, Inicio/Fin saltan,
 * Escape cierra y devuelve el foco al botón; un clic fuera también cierra.
 *
 * @param {{ label: string, items: {label: string, icon?: React.ComponentType, onSelect: () => void,
 *           danger?: boolean}[], disabled?: boolean }} props `label` es el aria-label del botón
 */
export default function RowMenu({ label, items, disabled = false }) {
    const [open, setOpen] = useState(false);
    const buttonRef = useRef(null);
    const menuRef = useRef(null);
    const id = useId();

    const focusItem = (index) => {
        const nodes = menuRef.current?.querySelectorAll('[role="menuitem"]');
        if (!nodes?.length) return;
        nodes[(index + nodes.length) % nodes.length].focus();
    };

    useEffect(() => {
        if (!open) return undefined;
        focusItem(0);
        const onPointer = (event) => {
            if (!menuRef.current?.contains(event.target) && !buttonRef.current?.contains(event.target)) {
                setOpen(false);
            }
        };
        document.addEventListener('pointerdown', onPointer);
        return () => document.removeEventListener('pointerdown', onPointer);
    }, [open]);

    const close = (returnFocus = true) => {
        setOpen(false);
        if (returnFocus) buttonRef.current?.focus();
    };

    const onMenuKey = (event) => {
        const nodes = [...menuRef.current.querySelectorAll('[role="menuitem"]')];
        const index = nodes.indexOf(document.activeElement);
        if (event.key === 'ArrowDown') { event.preventDefault(); focusItem(index + 1); }
        else if (event.key === 'ArrowUp') { event.preventDefault(); focusItem(index - 1); }
        else if (event.key === 'Home') { event.preventDefault(); focusItem(0); }
        else if (event.key === 'End') { event.preventDefault(); focusItem(nodes.length - 1); }
        else if (event.key === 'Escape') { event.preventDefault(); close(); }
        else if (event.key === 'Tab') { close(false); }
    };

    return (
        <div className={styles.wrap}>
            <button
                ref={buttonRef}
                type="button"
                className={styles.trigger}
                aria-label={label}
                aria-haspopup="menu"
                aria-expanded={open}
                aria-controls={open ? id : undefined}
                disabled={disabled}
                onClick={() => setOpen((v) => !v)}
                onKeyDown={(event) => {
                    if (event.key === 'ArrowDown' && !open) { event.preventDefault(); setOpen(true); }
                }}
            >
                <MoreIcon size={18} />
            </button>
            {open && (
                <ul id={id} ref={menuRef} role="menu" aria-label={label} className={styles.menu} onKeyDown={onMenuKey}>
                    {items.map(({ label: itemLabel, icon: Icon, onSelect, danger }) => (
                        <li key={itemLabel} role="none">
                            <button
                                type="button"
                                role="menuitem"
                                tabIndex={-1}
                                className={`${styles.item} ${danger ? styles.danger : ''}`}
                                onClick={() => {
                                    close(false);
                                    onSelect();
                                }}
                            >
                                {Icon && <Icon size={16} />}
                                {itemLabel}
                            </button>
                        </li>
                    ))}
                </ul>
            )}
        </div>
    );
}
