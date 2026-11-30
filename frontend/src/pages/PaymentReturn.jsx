import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getAccountPlan } from '../api/accountPlan';
import styles from './Premium.module.css';

const outcomes = {
    success: {
        symbol: '✓', title: '¡Tu plan Premium está activo!',
        description: 'Tu plan Premium está activo. Ya puedes disfrutar de consultas de IA ilimitadas y beneficios ampliados.',
        action: 'Ir a mi plan y consumo', to: '/mi-plan', secondary: 'Explorar ofertas', secondaryTo: '/explorar',
    },
    pending: {
        symbol: '⌛', title: 'Pago en proceso de verificación',
        description: 'La confirmación puede tardar unos minutos. Puedes salir de esta pantalla y consultar tu plan más tarde.',
        action: 'Ver estado en Mi plan', to: '/mi-plan', secondary: 'Contactar a soporte', secondaryTo: '/contacto',
    },
    rejected: {
        symbol: '!', title: 'No pudimos procesar tu pago',
        description: 'Mercado Pago indicó que el pago no se completó. Puedes revisar el saldo o la validación de tu banco e intentar nuevamente.',
        action: 'Intentar de nuevo', to: '/premium', secondary: 'Ir a mi plan', secondaryTo: '/mi-plan',
    },
    canceled: {
        symbol: '×', title: 'Proceso de pago cancelado o expirado',
        description: 'La sesión de pago terminó antes de completar el proceso. Puedes volver a planes para retomarlo.',
        action: 'Intentar de nuevo', to: '/premium', secondary: 'Ir a mi cuenta', secondaryTo: '/perfil',
    },
};

const aliases = new Map([
    ['success', 'success'], ['approved', 'success'], ['accredited', 'success'],
    ['processed', 'success'], ['pending', 'pending'], ['in_process', 'pending'],
    ['rejected', 'rejected'], ['failure', 'rejected'], ['failed', 'rejected'],
    ['cancelled', 'canceled'], ['canceled', 'canceled'], ['expired', 'canceled'],
]);

export default function PaymentReturn() {
    const [params] = useSearchParams();
    const status = aliases.get(params.get('status'))
        ?? aliases.get(params.get('collection_status'))
        ?? aliases.get(params.get('checkout'))
        ?? 'pending';
    const [plan, setPlan] = useState(null);

    useEffect(() => {
        const controller = new AbortController();
        getAccountPlan(controller.signal)
            .then(account => {
                if (!controller.signal.aborted) setPlan(account.plan);
            })
            .catch(() => {});
        return () => controller.abort();
    }, []);

    const state = status === 'success' && plan !== 'PREMIUM' ? 'pending' : status;
    const outcome = outcomes[state];
    const externalReference = params.get('external_reference');
    const paymentReference = params.get('order_id') || params.get('payment_id');

    return (
        <section className={`${styles.page} ${styles.returnPage}`}>
            <article className={styles.result} data-state={state}>
                <div className={styles.resultBody}>
                    <span className={styles.symbol} aria-hidden="true">{outcome.symbol}</span>
                    {plan && <p className={styles.pill}>Plan vigente: {plan === 'PREMIUM' ? 'Premium' : 'Gratuito'}</p>}
                    <h1>{outcome.title}</h1>
                    <p>{outcome.description}</p>
                    {(externalReference || paymentReference) && (
                        <dl className={styles.references}>
                            {paymentReference && <div><dt>Ref. Mercado Pago</dt><dd>{paymentReference}</dd></div>}
                            {externalReference && <div><dt>Ref. interna</dt><dd>{externalReference}</dd></div>}
                        </dl>
                    )}
                    {state === 'success' && <div className={styles.notice}>
                        <h2>Tus beneficios Premium</h2>
                        <p>Consultas de IA ilimitadas, recetas inteligentes y más capacidad de seguimiento de precios.</p>
                    </div>}
                    {state === 'pending' && <ol className={styles.steps}>
                        <li>Envío a la pasarela</li><li>Validación del pago</li><li>Activación de Premium</li>
                    </ol>}
                    {state === 'rejected' && <div className={styles.notice}>
                        <h2>¿Qué puedes revisar antes de reintentar?</h2>
                        <p>Comprueba el saldo o cupo disponible, la vigencia de la sesión y la autorización de seguridad de tu banco.</p>
                    </div>}
                    {state === 'canceled' && <div className={styles.notice}>
                        <h2>Puedes retomar la suscripción</h2>
                        <p>Desde Hazte Premium puedes iniciar un nuevo intento cuando lo desees.</p>
                    </div>}
                </div>
                <div className={styles.actions}>
                    <Link className={styles.primary} to={outcome.to}>{outcome.action}</Link>
                    <Link className={styles.secondary} to={outcome.secondaryTo}>{outcome.secondary}</Link>
                    {state === 'canceled' && <Link className={styles.secondary} to="/">Volver al inicio</Link>}
                </div>
            </article>
            <div className={styles.support}>
                <article className={styles.card}><h2>¿Inconsistencia con tu pago?</h2><Link to="/contacto">Contactar a soporte</Link></article>
                <article className={styles.card}><h2>Procesamiento con Mercado Pago</h2><p>Consulta el detalle del pago en tu cuenta de Mercado Pago.</p></article>
                <article className={styles.card}><h2>Condiciones de la suscripción</h2><Link to="/terminos">Consultar términos del servicio</Link></article>
            </div>
        </section>
    );
}
