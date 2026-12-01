import { useState } from 'react';
import Dialog from '@/components/ui/Dialog/Dialog';
import styles from './Admin.module.css';

/**
 * Confirmación de una acción sobre un registro de la administración (desactivar o eliminar).
 * `onConfirm` es asíncrona: si falla, el mensaje se muestra aquí y el diálogo sigue abierto;
 * si sale bien, la pantalla que lo abrió lo cierra.
 *
 * @param {string} title
 * @param {string} [subtitle] - normalmente el nombre del registro
 * @param {string} message - qué va a pasar
 * @param {string} confirmLabel
 * @param {boolean} [danger] - botón rojo para acciones irreversibles
 * @param {React.ReactNode} [children] - contenido extra bajo el mensaje (por ejemplo, de qué depende el registro)
 * @param {boolean} [confirmDisabled] - apaga el botón de confirmar (por ejemplo, mientras carga el detalle)
 * @param {function} onConfirm
 * @param {function} onClose
 */
export default function ConfirmDialog({
    title,
    subtitle,
    message,
    confirmLabel,
    danger = false,
    children,
    confirmDisabled = false,
    onConfirm,
    onClose,
}) {
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState(null);

    const handleConfirm = async () => {
        setError(null);
        setSubmitting(true);
        try {
            await onConfirm();
        } catch (err) {
            setError(err.status === 401 ? 'Tu sesión expiró. Inicia sesión de nuevo.' : err.message);
            setSubmitting(false);
        }
    };

    // Mientras la acción está en curso no se deja cerrar con Esc ni con la X
    const handleClose = () => {
        if (!submitting) onClose();
    };

    return (
        <Dialog title={title} subtitle={subtitle} onClose={handleClose}>
            <p className={styles.dialogText}>{message}</p>
            {children}
            {error && <div className={styles.formError} role="alert">{error}</div>}
            <div className={styles.dialogActions}>
                <button type="button" className={styles.secondary} onClick={handleClose} disabled={submitting}>
                    Cancelar
                </button>
                <button
                    type="button"
                    className={danger ? styles.danger : styles.primary}
                    onClick={handleConfirm}
                    disabled={submitting || confirmDisabled}
                >
                    {submitting ? 'Procesando...' : confirmLabel}
                </button>
            </div>
        </Dialog>
    );
}