import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { getAccountPlan, getFreePlanLimits } from '../api/accountPlan';
import { startCheckout } from '../api/checkout';
import styles from './Premium.module.css';

const features = [
    ['Consultas de IA al mes', 'aiQueries', 'consultas', 'Cuota ilimitada'],
    ['Recetas inteligentes al mes', 'recipes', 'recetas', 'Cuotas ilimitadas'],
    ['Productos seguidos simultáneos', 'follows', 'seguimientos', 'Seguimientos ilimitados'],
    ['Longitud de mensaje de IA', 'maxMessageChars', 'caracteres', 'Ampliado'],
];

const questions = [
    ['¿Cómo funciona la activación con Mercado Pago?', 'Al suscribirte, pasarás al checkout de Mercado Pago. Premium se activa cuando PreciosCo confirma tu pago.'],
    ['¿Puedo cancelar mi plan en cualquier momento?', 'Puedes consultar las condiciones de tu plan en los términos del servicio o contactar a soporte.'],
    ['¿Qué métodos de pago son aceptados?', 'Mercado Pago muestra los medios disponibles para tu compra en el checkout.'],
];

export default function Premium() {
    const [attempt, setAttempt] = useState(0);
    const [result, setResult] = useState(null);
    const [checkoutError, setCheckoutError] = useState('');
    const [submitting, setSubmitting] = useState(false);
    const checkoutInProgress = useRef(false);

    useEffect(() => {
        const controller = new AbortController();
        Promise.all([getAccountPlan(controller.signal), getFreePlanLimits(controller.signal)])
            .then(([account, freeLimits]) => {
                if (!controller.signal.aborted) setResult({ account, freeLimits });
            })
            .catch(error => {
                if (!controller.signal.aborted) setResult({ error });
            });
        return () => controller.abort();
    }, [attempt]);

    async function subscribe() {
        if (checkoutInProgress.current) return;
        checkoutInProgress.current = true;
        setSubmitting(true);
        setCheckoutError('');
        try {
            await startCheckout();
        } catch (error) {
            setCheckoutError(error.message);
            checkoutInProgress.current = false;
            setSubmitting(false);
        }
    }

    const account = result?.account;
    const premium = account?.plan === 'PREMIUM';

    return (
        <section className={styles.page}>
            <h1>Más de PreciosCo con Premium</h1>
            <p>Amplía tu capacidad de consulta y seguimiento inteligente en todos los comercios del país.</p>
            {!result && <div className={styles.notice} role="status">Consultando estado de tu plan…</div>}
            {result?.error && (
                <div className={styles.notice} role="alert">
                    <p>No pudimos cargar la información de tu plan.</p>
                    <button type="button" className={styles.secondary} onClick={() => {
                        setResult(null);
                        setAttempt(value => value + 1);
                    }}>Reintentar</button>
                </div>
            )}
            {result && <div className={styles.plans}>
                {[false, true].map(isPremium => {
                    const current = account && isPremium === premium;
                    const configuredPrice = import.meta.env.VITE_PREMIUM_PRICE_COP;
                    const price = configuredPrice
                        ? new Intl.NumberFormat('es-CO').format(Number(configuredPrice))
                        : '19.900';
                    return (
                        <article key={String(isPremium)} className={`${styles.card} ${isPremium ? styles.highlight : ''}`}>
                            {isPremium && <span className={styles.badge}>Recomendado Premium</span>}
                            <div className={styles.cardHeading}>
                                <h2>Plan {isPremium ? 'Premium' : 'Gratuito'}</h2>
                                {current && <span className={styles.pill}>Plan actual</span>}
                            </div>
                            <p><strong className={styles.price}>{'$'}{isPremium ? price : '0'} COP</strong> / mes</p>
                            <p>{isPremium ? 'Optimiza tus compras y monitorea tus ahorros.' : 'Tu punto de partida para comparar precios esenciales.'}</p>
                            <dl className={styles.features}>
                                {features.map(([label, key, unit, paid]) => (
                                    <div key={label}>
                                        <dt>{label}</dt>
                                        <dd>{isPremium ? paid : result.freeLimits ? `${result.freeLimits[key]} ${unit}` : 'No disponible'}</dd>
                                    </div>
                                ))}
                            </dl>
                            {isPremium && (premium ? (
                                <Link to="/mi-plan" className={styles.secondary}>Administrar suscripción</Link>
                            ) : (
                                <>
                                    <button type="button" className={styles.primary} disabled={!account || submitting} onClick={subscribe}>
                                        {submitting ? 'Abriendo Mercado Pago…' : 'Suscribirme a Premium'}
                                    </button>
                                    <p className={styles.caption}>El pago se procesa a través de Mercado Pago.</p>
                                    {checkoutError && <p role="alert">{checkoutError}</p>}
                                </>
                            ))}
                            {!isPremium && current && <span className={styles.secondary}>Tu plan activo</span>}
                        </article>
                    );
                })}
            </div>}
            <section className={`${styles.card} ${styles.faq}`}>
                <h2>Preguntas frecuentes</h2>
                {questions.map(([question, answer]) => (
                    <details key={question}><summary>{question}</summary><p>{answer}</p></details>
                ))}
            </section>
        </section>
    );
}
