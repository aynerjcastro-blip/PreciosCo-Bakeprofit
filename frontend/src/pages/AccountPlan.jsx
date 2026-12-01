import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getAccountPlan, subscribeToAccountPlanChanges } from '../api/accountPlan';
import styles from './AccountPlan.module.css';

const resetDateFormat = new Intl.DateTimeFormat('es-CO', { dateStyle: 'long' });

function PlanUsage({ label, unit, usage }) {
    const { used, limit, resetAt } = usage;

    return (
        <li className={styles.card}>
            <h3>{label}</h3>
            <p className={styles.value}>
                {limit === null ? `${used} · Sin tope` : `${used} de ${limit} ${unit}`}
            </p>
            {resetAt && <p className={styles.detail}>Se reinicia el {resetDateFormat.format(new Date(resetAt))}</p>}
        </li>
    );
}

function PlanSummary({ account }) {
    return (
        <>
            <p className={styles.currentPlan}>
                Plan vigente <strong>{account.plan === 'PREMIUM' ? 'Premium' : 'Gratuito'}</strong>
            </p>
            <h2>Consumo y límites</h2>
            <ul className={styles.usage}>
                <PlanUsage label="Consultas de IA" unit="consultas" usage={account.aiQueries} />
                <PlanUsage label="Recetas" unit="recetas" usage={account.recipeQueries} />
                <PlanUsage label="Seguimientos activos" unit="seguimientos" usage={account.follows} />
            </ul>
            <div className={styles.card}>
                <h3>Longitud del mensaje de IA</h3>
                <p className={styles.value}>
                    {account.maxMessageChars === null ? (
                        'Sin tope por plan'
                    ) : (
                        `Hasta ${account.maxMessageChars} caracteres por mensaje completo`
                    )}
                </p>
                {account.maxMessageChars !== null && (
                    <p className={styles.detail}>Incluye el mensaje y el historial enviado al asistente.</p>
                )}
            </div>
        </>
    );
}

function PlanLoadError({ error, retry }) {
    return (
        <div className={styles.state} role="alert">
            {error.status === 401 ? (
                <p>Tu sesión expiró. <Link to="/login">Iniciar sesión</Link></p>
            ) : (
                <p>{error.message}</p>
            )}
            <button type="button" className={styles.retry} onClick={retry}>Reintentar</button>
        </div>
    );
}

export default function AccountPlan() {
    const [requestVersion, setRequestVersion] = useState(0);
    const [result, setResult] = useState(null);
    const reload = useCallback(() => setRequestVersion(version => version + 1), []);

    useEffect(() => subscribeToAccountPlanChanges(reload), [reload]);

    useEffect(() => {
        const controller = new AbortController();
        getAccountPlan(controller.signal)
            .then(account => {
                if (!controller.signal.aborted) setResult({ requestVersion, account });
            })
            .catch(error => {
                if (!controller.signal.aborted) setResult({ requestVersion, error });
            });
        return () => controller.abort();
    }, [requestVersion]);

    const currentResult = result?.requestVersion === requestVersion ? result : null;
    const account = currentResult?.account;

    return (
        <section className={styles.page} aria-busy={!currentResult}>
            <header className={styles.heading}>
                <h1 className={styles.title}>Mi plan</h1>
                {account?.plan === 'FREE' && (
                    <Link to="/premium" className={styles.upgrade}>Hazte Premium</Link>
                )}
            </header>
            {!currentResult && <p className={styles.state} role="status">Cargando tu plan…</p>}
            {currentResult?.error && <PlanLoadError error={currentResult.error} retry={reload} />}
            {account && <PlanSummary account={account} />}
        </section>
    );
}
