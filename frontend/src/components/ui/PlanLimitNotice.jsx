import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import Dialog from './Dialog/Dialog';
import planStyles from '../../pages/AccountPlan.module.css';
import styles from './PlanLimitNotice.module.css';

const variants = new Map([
    ['AI_QUOTA_EXCEEDED', 'ia'],
    ['PLAN_LIMIT_REACHED', 'seguimientos'],
    ['MESSAGE_TOO_LONG_FREE_PLAN', 'mensaje'],
]);

export default function PlanLimitNotice() {
    const [notice, setNotice] = useState(null);
    const [toast, setToast] = useState(false);

    useEffect(() => {
        let timer;
        function report({ detail: error }) {
            if (error.code === 'RATE_LIMITED') {
                setToast(true);
                clearTimeout(timer);
                timer = setTimeout(() => setToast(false), 4500);
                return;
            }
            const variant = variants.get(error.code);
            if (variant) setNotice({ variant, message: error.message });
        }
        window.addEventListener('plan-request-error', report);
        return () => {
            clearTimeout(timer);
            window.removeEventListener('plan-request-error', report);
        };
    }, []);

    const close = () => setNotice(null);
    return (
        <>
            {toast && <div role="status" style={{ position: 'fixed', bottom: 16, left: 16, zIndex: 9999,
                padding: 16, borderRadius: 12, background: 'var(--bg-surface)', color: 'var(--text-primary)' }}>
                Estás haciendo muchas solicitudes seguidas, intenta de nuevo en un momento.
            </div>}
            {notice && <Dialog title="Límite gratuito alcanzado" onClose={close}
                centered={notice.variant === 'seguimientos'}
                subtitle={notice.variant === 'ia' ? 'Ya agotaste la cuota mensual de esta función de IA.' : notice.message}>
                {notice.variant === 'seguimientos' ? (
                    <div className={styles.actions}>
                        <Link to="/premium" onClick={close} className={planStyles.upgrade}>Suscribirme a Premium</Link>
                        <button type="button" onClick={close} className={`${planStyles.upgrade} ${styles.close}`}>Cerrar</button>
                    </div>
                ) : (
                    <>
                        <Link to="/premium" onClick={close}>Suscribirme a Premium</Link>{' '}
                        <button type="button" onClick={close}>Cerrar</button>
                    </>
                )}
            </Dialog>}
        </>
    );
}
