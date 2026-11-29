import styles from './Admin.module.css';

const dateFormat = new Intl.DateTimeFormat('es-CO', { dateStyle: 'medium' });

function formatDate(value) {
    return value ? dateFormat.format(new Date(value)) : '—';
}

/**
 * Tabla de clientes con sus acciones por fila: editar, historial, activar o desactivar, y eliminar.
 * Mientras una acción está en curso (`busyId`) los botones de esa fila se apagan.
 */
export default function UsersTable({ users, busyId, onEdit, onHistory, onActivate, onDeactivate, onDelete }) {
    return (
        <div className={styles.tableWrap}>
            <table className={styles.table}>
                <thead>
                    <tr>
                        <th scope="col">Nombre</th>
                        <th scope="col">Correo</th>
                        <th scope="col">Plan</th>
                        <th scope="col">Estado</th>
                        <th scope="col">Registro</th>
                        <th scope="col">Acciones</th>
                    </tr>
                </thead>
                <tbody>
                    {users.map((user) => {
                        const busy = busyId === user.id;
                        const premium = user.plan === 'PREMIUM';
                        return (
                            <tr key={user.id}>
                                <td className={styles.name}>{user.name}</td>
                                <td className={styles.email}>{user.email}</td>
                                <td>
                                    <span className={`${styles.badge} ${premium ? styles.badgePremium : styles.badgeFree}`}>
                                        {premium ? 'Premium' : 'Gratuito'}
                                    </span>
                                </td>
                                <td>
                                    <span className={`${styles.badge} ${user.active ? styles.badgeActive : styles.badgeInactive}`}>
                                        {user.active ? 'Activo' : 'Inactivo'}
                                    </span>
                                </td>
                                <td>{formatDate(user.registrationDate)}</td>
                                <td>
                                    <div className={styles.actions}>
                                        <button
                                            type="button"
                                            className={styles.rowAction}
                                            aria-label={`Editar a ${user.name}`}
                                            disabled={busy}
                                            onClick={() => onEdit(user)}
                                        >
                                            Editar
                                        </button>
                                        <button
                                            type="button"
                                            className={styles.rowAction}
                                            aria-label={`Ver historial de ${user.name}`}
                                            disabled={busy}
                                            onClick={() => onHistory(user)}
                                        >
                                            Historial
                                        </button>
                                        {user.active ? (
                                            <button
                                                type="button"
                                                className={styles.rowAction}
                                                aria-label={`Desactivar a ${user.name}`}
                                                disabled={busy}
                                                onClick={() => onDeactivate(user)}
                                            >
                                                Desactivar
                                            </button>
                                        ) : (
                                            <button
                                                type="button"
                                                className={styles.rowAction}
                                                aria-label={`Activar a ${user.name}`}
                                                disabled={busy}
                                                onClick={() => onActivate(user)}
                                            >
                                                Activar
                                            </button>
                                        )}
                                        <button
                                            type="button"
                                            className={`${styles.rowAction} ${styles.rowActionDanger}`}
                                            aria-label={`Eliminar a ${user.name}`}
                                            disabled={busy}
                                            onClick={() => onDelete(user)}
                                        >
                                            Eliminar
                                        </button>
                                    </div>
                                </td>
                            </tr>
                        );
                    })}
                </tbody>
            </table>
        </div>
    );
}