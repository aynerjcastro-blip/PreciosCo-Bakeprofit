/**
 * Opciones de un <select>: una lista plana ({value, label}) o grupos ({label, options}) que se
 * muestran como <optgroup>. Lo usan los filtros y los formularios del catálogo.
 */
export default function OptionList({ items }) {
    return items.map((item) => (item.options
        ? (
            <optgroup key={item.label} label={item.label}>
                {item.options.map((option) => (
                    <option key={option.value} value={option.value}>{option.label}</option>
                ))}
            </optgroup>
        )
        : <option key={item.value} value={item.value}>{item.label}</option>));
}