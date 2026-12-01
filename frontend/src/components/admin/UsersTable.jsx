import styles from './Admin.module.css';
import table from './UsersTable.module.css';
import RowMenu from './RowMenu';
import { EditIcon, GoogleIcon, HistoryIcon, PowerIcon, StarIcon, TrashIcon } from './AdminIcons';

const dateFormat = new Intl.DateTimeFormat('es-CO', { dateStyle: 'medium' });

function formatDate(value) {
    return value ? dateFormat.format(new Date(value)) : '—';
}

/** Iniciales para el avatar: «Maritza Benavidez» -> «MB»; un correo usa su primera letra. */
function initials(name) {
    const words = (name ?? '').replace(/@.*/, '').split(/[\s._-]+/).filter(Boolean);
    return ((words[0]?.[0] ?? '?') + (words[1]?.[0] ?? '')).toUpperCase();
}

/** Tono del avatar estable por cliente (no depende del orden de la lista). */
function avatarTone(id) {
    return table[`tone${(Number(id) || 0) % 6}`];
}

/**
 * Tabla de clientes (HU-44). Editar queda a la vista; historial, activar/desactivar y eliminar van
 * en el menú "⋯" de cada fila. Mientras una acción está en curso (`busyId`) la fila se apaga.
 */
export default function UsersTable({ users, busyId, onEdit, onHistory, onActivate, onDeactivate, onDelete }) {
    return (
        <div className={styles.tableWrap}>
            <table className={`${styles.table} ${table.table}`}>
                <caption className={styles.srOnly}>Clientes de PreciosCo</caption>
                <thead>
                    <tr>
                        <th scope="col">Cliente</th>
                        <th scope="col">Plan</th>
                        <th scope="col">Estado</th>
                        <th scope="col">Registro</th>
                        <th scope="col"><span className={styles.srOnly}>Acciones</span></th>
                    </tr>
                </thead>
                <tbody>
                    {users.map((user) => {
                        const busy = busyId === user.id;
                        const premium = user.plan === 'PREMIUM';
                        return (
                            <tr key={user.id} className={`${premium ? table.premiumRow : ''} ${busy ? table.busy : ''}`}>
                                <td>
                                    <div className={table.who}>
                                        <span className={`${table.avatar} ${avatarTone(user.id)}`} aria-hidden="true">
                                            {initials(user.name)}
                                        </span>
                                        <span className={table.identity}>
                                            <span className={table.name}>
                                                {user.name}
                                                {user.authProvider === 'GOOGLE' && (
                                                    <span className={table.provider} title="Entra con su cuenta de Google">
                                                        <GoogleIcon size={12} />
                                                        <span>Google</span>
                                                    </span>
                                                )}
                                            </span>
                                            <span className={table.email} title={user.email}>{user.email}</span>
                                        </span>
                                    </div>
                                </td>
                                <td>
                                    <span className={`${styles.badge} ${premium ? styles.badgePremium : styles.badgeFree} ${table.badgeIcon}`}>
                                        {premium && <StarIcon size={12} />}
                                        {premium ? 'Premium' : 'Gratuito'}
                                    </span>
                                </td>
                                <td>
                                    <span className={`${styles.badge} ${user.active ? styles.badgeActive : styles.badgeInactive} ${table.badgeIcon}`}>
                                        <span className={`${table.dot} ${user.active ? table.dotOn : ''}`} aria-hidden="true" />
                                        {user.active ? 'Activo' : 'Inactivo'}
                                    </span>
                                </td>
                                <td className={table.date}>{formatDate(user.registrationDate)}</td>
                                <td>
                                    <div className={table.actions}>
                                        <button
                                            type="button"
                                            className={table.editButton}
                                            aria-label={`Editar a ${user.name}`}
                                            disabled={busy}
                                            onClick={() => onEdit(user)}
                                        >
                                            <EditIcon size={15} />
                                            <span>Editar</span>
                                        </button>
                                        <RowMenu
                                            label={`Más acciones para ${user.name}`}
                                            disabled={busy}
                                            items={[
                                                { label: 'Ver historial', icon: HistoryIcon, onSelect: () => onHistory(user) },
                                                user.active
                                                    ? { label: 'Desactivar', icon: PowerIcon, onSelect: () => onDeactivate(user) }
                                                    : { label: 'Activar', icon: PowerIcon, onSelect: () => onActivate(user) },
                                                { label: 'Eliminar cuenta', icon: TrashIcon, danger: true, onSelect: () => onDelete(user) },
                                            ]}
                                        />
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
