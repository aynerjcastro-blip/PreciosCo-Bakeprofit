import { NavLink, Outlet } from 'react-router-dom';
import { ActivityIcon, ChartLineIcon, TagIcon, TrophyIcon, UsersIcon } from '@/components/admin/AdminIcons';
import styles from './AdminLayout.module.css';

/**
 * Secciones del dashboard del administrador. Para sumar una nueva (precios...)
 * basta con agregarla aquí y declarar su ruta hija de /admin en App.jsx.
 */
const SECTIONS = [
    { to: '/admin/clientes', label: 'Clientes', Icon: UsersIcon },
    { to: '/admin/metricas', label: 'Métricas de clientes', Icon: ActivityIcon },
    { to: '/admin/rankings', label: 'Rankings de productos', Icon: TrophyIcon },
    { to: '/admin/catalogo', label: 'Catálogo', Icon: TagIcon },
    { to: '/admin/precios', label: 'Historial de precios', Icon: ChartLineIcon },
];

/**
 * Marco común de las pantallas del dashboard (HU-44, HU-45, HU-46, HT-26, HT-27): barra de secciones
 * arriba y, debajo, la pantalla de la sección activa. Va dentro de AdminRoute, que ya exige el rol ADMIN.
 */
export default function AdminLayout() {
    return (
        <>
            <nav className={styles.bar} aria-label="Secciones del panel de administración">
                <div className={styles.inner}>
                    <span className={styles.badge}>Panel admin</span>
                    <ul className={styles.tabs}>
                        {SECTIONS.map(({ to, label, Icon }) => (
                            <li key={to}>
                                <NavLink
                                    to={to}
                                    className={({ isActive }) => `${styles.tab} ${isActive ? styles.tabActive : ''}`}
                                >
                                    <Icon size={17} />
                                    {label}
                                </NavLink>
                            </li>
                        ))}
                    </ul>
                </div>
            </nav>
            <Outlet />
        </>
    );
}
