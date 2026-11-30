import styles from './RankingCard.module.css';

const numberFormat = new Intl.NumberFormat('es-CO');

/** Ancho mínimo de la barra, para que un conteo pequeño frente al primero siga viéndose. */
const MIN_BAR_PERCENT = 4;

/**
 * Tarjeta de un ranking de productos (HU-46): posición, producto, marca (o categoría si no tiene) y
 * conteo con una barra proporcional al primero de la lista.
 *
 * @param {object} props
 * @param {string} props.title - título de la tarjeta
 * @param {string} [props.hint] - texto de apoyo bajo el título
 * @param {{one: string, other: string}} props.unit - unidad del conteo, en singular y plural
 * @param {{position: number, productId: number, name: string, brand: string|null, category: string, count: number}[]|null} props.items
 *   filas del ranking; null mientras no hay datos
 * @param {boolean} [props.loading] - muestra la barra de carga
 * @param {string|null} [props.errorMessage] - motivo del error cuando no hay datos que mostrar
 * @param {string} props.emptyText - texto cuando el ranking está vacío
 * @param {import('react').ReactNode} [props.children] - controles extra en el encabezado (p. ej. el periodo)
 */
export default function RankingCard({ title, hint, unit, items, loading = false, errorMessage = null, emptyText, children }) {
    const max = items ? items.reduce((highest, item) => Math.max(highest, item.count), 0) : 0;

    let body;
    if (items === null && errorMessage) {
        body = <p className={`${styles.state} ${styles.stateError}`} role="alert">{errorMessage}</p>;
    } else if (items === null) {
        body = <p className={styles.state}>Cargando...</p>;
    } else if (items.length === 0) {
        body = <p className={styles.state}>{emptyText}</p>;
    } else {
        body = (
            <ol className={styles.list}>
                {items.map((item) => {
                    const percent = max > 0 ? Math.max(MIN_BAR_PERCENT, (item.count / max) * 100) : 0;
                    return (
                        <li key={item.productId} className={styles.row}>
                            <span className={`${styles.position} ${item.position <= 3 ? styles.positionTop : ''}`}>
                                {item.position}
                            </span>
                            <span className={styles.info}>
                                <span className={styles.name} title={item.name}>{item.name}</span>
                                <span className={styles.detail}>{item.brand ?? item.category}</span>
                            </span>
                            <span className={styles.count}>
                                {numberFormat.format(item.count)}{' '}
                                <span className={styles.unit}>{item.count === 1 ? unit.one : unit.other}</span>
                            </span>
                            <span className={styles.track} aria-hidden="true">
                                <span className={styles.fill} style={{ width: `${percent}%` }} />
                            </span>
                        </li>
                    );
                })}
            </ol>
        );
    }

    return (
        <section className={styles.card} aria-label={title}>
            {loading && <div className={styles.loadingBar} role="progressbar" aria-label={`Cargando: ${title}`} />}
            <header className={styles.header}>
                <div>
                    <h2 className={styles.title}>{title}</h2>
                    {hint && <p className={styles.hint}>{hint}</p>}
                </div>
                {children}
            </header>
            {body}
        </section>
    );
}