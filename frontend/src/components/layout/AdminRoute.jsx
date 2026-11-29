import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '@/context/useAuth';

/**
 * Encapsula las rutas del panel de administración (HU-44).
 * Sin sesión lleva al login; con sesión pero sin rol ADMIN lleva al inicio.
 *
 * Es solo comodidad de la interfaz: quien de verdad decide es el backend, que responde 403
 * a cualquier petición de /api/admin sin rol ADMIN.
 */
export default function AdminRoute() {
    const { isAuthenticated, loading, user } = useAuth();
    const location = useLocation();

    // Mientras se verifica la sesión inicial no se realiza ninguna redirección
    if (loading) {
        return <div className="loading-container">Verificando sesión...</div>;
    }

    if (!isAuthenticated) {
        return <Navigate to="/login" state={{ from: location }} replace />;
    }

    if (user?.role !== 'ADMIN') {
        return <Navigate to="/" replace />;
    }

    return <Outlet />;
}