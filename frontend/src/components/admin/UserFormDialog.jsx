import { useId, useState } from 'react';
import { createUser, updateUser } from '@/api/admin';
import Dialog from '@/components/ui/Dialog/Dialog';
import styles from './Admin.module.css';

/**
 * Formulario para crear un cliente o editar el que se recibe en `user`.
 *
 * Al crear no se pide contraseña: el cliente recibe un correo con un enlace para elegirla.
 * Las cuentas de Google no pueden cambiar de correo (el backend también lo impide).
 *
 * @param {object} [user] - cliente a editar; sin él, el formulario crea uno nuevo
 * @param {function} onClose
 * @param {function} onSaved - recibe { kind: 'created' | 'updated', user, emailSent?, emailChanged? }
 */
export default function UserFormDialog({ user, onClose, onSaved }) {
    const isEdit = Boolean(user);
    const isGoogle = user?.authProvider === 'GOOGLE';
    const nameId = useId();
    const emailId = useId();

    const [name, setName] = useState(user?.name ?? '');
    const [email, setEmail] = useState(user?.email ?? '');
    const [error, setError] = useState(null);
    const [submitting, setSubmitting] = useState(false);

    const canSubmit = name.trim() !== '' && email.trim() !== '' && !submitting;

    const handleClose = () => {
        if (!submitting) onClose();
    };

    const handleSubmit = async (event) => {
        event.preventDefault();
        if (!canSubmit) return;

        setError(null);
        setSubmitting(true);
        try {
            const data = { name: name.trim(), email: email.trim() };
            if (isEdit) {
                const updated = await updateUser(user.id, data);
                onSaved({ kind: 'updated', user: updated, emailChanged: updated.email !== user.email });
            } else {
                const created = await createUser(data);
                onSaved({ kind: 'created', user: created.user, emailSent: created.emailSent });
            }
        } catch (err) {
            if (err.status === 409) setError('Ya existe una cuenta con ese correo.');
            else if (err.status === 401) setError('Tu sesión expiró. Inicia sesión de nuevo.');
            else setError(err.message);
            setSubmitting(false);
        }
    };

    return (
        <Dialog
            title={isEdit ? 'Editar cliente' : 'Nuevo cliente'}
            subtitle={isEdit ? user.email : undefined}
            onClose={handleClose}
        >
            <form className={styles.form} onSubmit={handleSubmit}>
                <div className={styles.field}>
                    <label className={styles.label} htmlFor={nameId}>Nombre</label>
                    <input
                        id={nameId}
                        className={styles.control}
                        type="text"
                        maxLength={100}
                        autoComplete="off"
                        value={name}
                        onChange={(event) => setName(event.target.value)}
                        disabled={submitting}
                        required
                    />
                </div>

                <div className={styles.field}>
                    <label className={styles.label} htmlFor={emailId}>Correo</label>
                    <input
                        id={emailId}
                        className={styles.control}
                        type="email"
                        maxLength={255}
                        autoComplete="off"
                        value={email}
                        onChange={(event) => setEmail(event.target.value)}
                        disabled={submitting || isGoogle}
                        required
                    />
                    {isGoogle && (
                        <span className={styles.hint}>
                            Esta cuenta inició sesión con Google, por eso su correo no se puede cambiar.
                        </span>
                    )}
                    {isEdit && !isGoogle && (
                        <span className={styles.hint}>
                            Si cambias el correo, el cliente deberá iniciar sesión de nuevo con el correo nuevo.
                        </span>
                    )}
                    {!isEdit && (
                        <span className={styles.hint}>
                            El cliente recibirá un correo con un enlace para elegir su contraseña.
                        </span>
                    )}
                </div>

                {error && <div className={styles.formError} role="alert">{error}</div>}

                <div className={styles.dialogActions}>
                    <button type="button" className={styles.secondary} onClick={handleClose} disabled={submitting}>
                        Cancelar
                    </button>
                    <button type="submit" className={styles.primary} disabled={!canSubmit}>
                        {submitting ? 'Guardando...' : isEdit ? 'Guardar cambios' : 'Crear cliente'}
                    </button>
                </div>
            </form>
        </Dialog>
    );
}