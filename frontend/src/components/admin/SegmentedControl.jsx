import styles from './SegmentedControl.module.css';

/**
 * Selector de opciones excluyentes (periodo, rango). Grupo de botones con aria-pressed: cada
 * opción se anuncia como activa o no, y se recorre con Tab.
 *
 * @param {{ options: {value: any, label: string}[], value: any, onChange: (v: any) => void,
 *           label: string, disabled?: boolean }} props `label` nombra el grupo para lectores de pantalla
 */
export default function SegmentedControl({ options, value, onChange, label, disabled = false }) {
    return (
        <div className={styles.group} role="group" aria-label={label}>
            {options.map((option) => {
                const active = option.value === value;
                return (
                    <button
                        key={String(option.value)}
                        type="button"
                        className={`${styles.option} ${active ? styles.active : ''}`}
                        aria-pressed={active}
                        onClick={() => onChange(option.value)}
                        disabled={disabled}
                    >
                        {option.label}
                    </button>
                );
            })}
        </div>
    );
}
