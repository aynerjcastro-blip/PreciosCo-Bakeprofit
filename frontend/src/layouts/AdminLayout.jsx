import { NavLink, Outlet } from 'react-router-dom';
import styles from './AdminLayout.module.css';

/**
 * Secciones del dashboard del administrador. Para sumar una nueva (catálogo, precios...)
 * basta con agregarla aquí y declarar su ruta hija de /admin en App.jsx.
 */
const SECTIONS = [
    { to: '/admin/clientes', label: 'Clientes totales' },
    { to: '/admin/metricas', label: 'Métricas de clientes' },
    { to: '/admin/rankings', label: 'Rankings de productos' },
    { to: '/admin/precios', label: 'Historial de precios' },
];

/**
 * Marco común de las pantallas del dashboard (HU-44, HU-45, HU-46): barra de secciones arriba y, debajo,
 * la pantalla de la sección activa. Va dentro de AdminRoute, que ya exige el rol ADMIN.
 */
export default function AdminLayout() {
    return (
        <>
            <nav className={styles.bar} aria-label="Secciones del dashboard">
                <ul className={styles.tabs}>
                    {SECTIONS.map((section) => (
                        <li key={section.to}>
                            <NavLink
                                to={section.to}
                                className={({ isActive }) => `${styles.tab} ${isActive ? styles.tabActive : ''}`}
                            >
                                {section.label}
                            </NavLink>
                        </li>
                    ))}
                </ul>
            </nav>
            <Outlet />
        </>
    );
}