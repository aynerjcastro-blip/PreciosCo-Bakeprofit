import s from '@/components/ai/PartsCard.module.css';
import { CheckIcon, ExternalIcon } from '@/components/ui/icons/ChatIcons';

const COP = new Intl.NumberFormat('es-CO', {
    style: 'currency',
    currency: 'COP',
    maximumFractionDigits: 0,
});

function formatPrice(value) {
    return value == null ? '' : COP.format(Number(value));
}

function OfferLink({ offer, best }) {
    const content = (
        <>
            <span className={s.offerStore}>{offer.store}</span>
            <span className={s.offerPrice}>{formatPrice(offer.price)}</span>
            {offer.url && <ExternalIcon />}
        </>
    );
    const className = `${s.offer} ${best ? s.best : ''}`;
    return offer.url ? (
        <a className={className} href={offer.url} target="_blank" rel="noopener noreferrer"
            title={`Ver en ${offer.store}`}>
            {content}
        </a>
    ) : (
        <span className={className}>{content}</span>
    );
}

/**
 * Repuestos encontrados en el catálogo, con el precio de cada tienda. La búsqueda y el orden
 * vienen del backend; aquí solo se muestran. "Lo menciona la tienda" no es una verificación
 * de compatibilidad: el aviso se muestra aparte en el mensaje.
 *
 * @param {{ result: { part: string|null, vehicle: string|null, reference: string|null, options: Array } }} props
 */
export default function PartsCard({ result }) {
    const { part, vehicle, reference, options = [] } = result;
    if (options.length === 0) return null;

    return (
        <section className={s.card} aria-label="Repuestos encontrados">
            <header className={s.header}>
                <span className={s.title}>Encontrado en el catálogo</span>
                <div className={s.tags}>
                    {part && <span className={s.tag}>{part}</span>}
                    {vehicle && <span className={s.tag}>{vehicle}</span>}
                    {reference && <span className={s.tag}>Ref. {reference}</span>}
                </div>
            </header>

            <ul className={s.list}>
                {options.map((o, i) => {
                    const [cheapest, ...others] = o.offers;
                    const saving = others.length > 0
                        ? Number(others[others.length - 1].price) - Number(cheapest.price)
                        : 0;
                    return (
                        <li key={o.productId ?? i} className={s.item} style={{ '--i': i }}>
                            <div className={s.info}>
                                <span className={s.name}>{o.name}</span>
                                <span className={s.meta}>
                                    {[o.brand, o.reference && `Ref. ${o.reference}`].filter(Boolean).join(' · ')}
                                </span>
                                <div className={s.badges}>
                                    {o.referenceMatch && (
                                        <span className={`${s.badge} ${s.badgeOk}`}>
                                            <CheckIcon /> Coincide con tu referencia
                                        </span>
                                    )}
                                    {vehicle && (
                                        <span className={`${s.badge} ${o.vehicleMatch ? s.badgeOk : ''}`}>
                                            {o.vehicleMatch
                                                ? 'La tienda la publica para tu vehículo'
                                                : 'El nombre no menciona tu vehículo'}
                                        </span>
                                    )}
                                    {saving > 0 && (
                                        <span className={`${s.badge} ${s.badgeSaving}`}>
                                            Ahorras {formatPrice(saving)}
                                        </span>
                                    )}
                                </div>
                            </div>
                            <div className={s.offers}>
                                <OfferLink offer={cheapest} best={others.length > 0} />
                                {others.map(offer => (
                                    <OfferLink key={offer.store} offer={offer} />
                                ))}
                            </div>
                        </li>
                    );
                })}
            </ul>
        </section>
    );
}
