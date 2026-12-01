import { lazy, Suspense } from 'react';
import { BrowserRouter, Navigate, Routes, Route, useLocation } from 'react-router-dom';
import MainLayout from './layouts/MainLayout';
import AdminLayout from './layouts/AdminLayout';
import Home from './pages/Home';
import Comparator from './pages/Comparator';
import Search from './pages/Search';
import ProtectedRoute from './components/layout/ProtectedRoute';
import AdminRoute from './components/layout/AdminRoute';
import Followed from './pages/Followed';
import AccountPlan from './pages/AccountPlan';
import Premium from './pages/Premium';
import PaymentReturn from './pages/PaymentReturn';
import AuthPage from './pages/AuthPage';
import ForgotPassword from '@/components/password/ForgotPassword';
import ResetPassword from '@/components/password/ResetPassword';
import Profile from '@/components/profile/Profile';
import SectionPresentation from './pages/SectionPresentation';
import Explore from './pages/Explore';
import AdminDashboard from './pages/AdminDashboard';
import AdminRankings from './pages/AdminRankings';
import AdminCatalog from './pages/AdminCatalog';
import Contact from './pages/Contact';
import Terms from './pages/legal/Terms';
import Privacy from './pages/legal/Privacy';
import { AuthProvider } from '@/context/AuthContext';
import PlanLimitNotice from './components/ui/PlanLimitNotice';

function ProfileEntry() {
  const { search } = useLocation();
  if (new URLSearchParams(search).has('checkout')) {
    return <Navigate to={{ pathname: '/premium/retorno', search }} replace />;
  }
  return <Profile />;
}

// La gráfica (recharts) pesa bastante: se descarga solo cuando el administrador abre las métricas
const AdminMetrics = lazy(() => import('./pages/AdminMetrics'));
// Historial de precios (HT-27): también usa recharts, se carga solo al abrirlo
const AdminPriceHistory = lazy(() => import('./pages/AdminPriceHistory'));

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <PlanLimitNotice />
        <Routes>
          {/* Layout Principal con Header y Footer compartidos */}
          <Route path="/" element={<MainLayout />}>
            {/* Rutas Públicas */}
            <Route index element={<Home />} />
            <Route path="comparador" element={<Comparator />} />
            <Route path="buscar" element={<Search />} />
            <Route path="/login" element={<AuthPage type="login" />} />
            <Route path="/register" element={<AuthPage type="register" />} />
            <Route path="/forgot-password" element={<ForgotPassword />} />
            <Route path="/reset-password" element={<ResetPassword />} />
            <Route path="/secciones/:slug" element={<SectionPresentation />} />
            <Route path="explorar" element={<Explore />} />
            <Route path="contacto" element={<Contact />} />
            <Route path="terminos" element={<Terms />} />
            <Route path="privacidad" element={<Privacy />} />

            {/* Rutas Protegidas (Requieren Login) */}
            <Route element={<ProtectedRoute />}>
              <Route path="seguidos" element={<Followed />} />
              <Route path="mi-plan" element={<AccountPlan />} />
              <Route path="premium" element={<Premium />} />
              <Route path="premium/retorno" element={<PaymentReturn />} />
              <Route path="perfil" element={<ProfileEntry />} />
            </Route>

            {/* Rutas de Administración (Requieren rol ADMIN) */}
            <Route element={<AdminRoute />}>
              <Route path="admin" element={<AdminLayout />}>
                <Route index element={<Navigate to="clientes" replace />} />
                <Route path="clientes" element={<AdminDashboard />} />
                <Route
                  path="metricas"
                  element={(
                    <Suspense fallback={<div className="loading-container">Cargando métricas...</div>}>
                      <AdminMetrics />
                    </Suspense>
                  )}
                />
                <Route path="rankings" element={<AdminRankings />} />
                <Route path="catalogo" element={<AdminCatalog />} />
                <Route
                  path="precios"
                  element={(
                    <Suspense fallback={<div className="loading-container">Cargando historial...</div>}>
                      <AdminPriceHistory />
                    </Suspense>
                  )}
                />
              </Route>
            </Route>
          </Route>
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}
