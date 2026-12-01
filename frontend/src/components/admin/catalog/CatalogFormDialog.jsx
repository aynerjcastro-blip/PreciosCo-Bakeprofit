import { useId, useState } from 'react';
import { createCatalogItem, updateCatalogItem } from '@/api/admin';
import styles from '@/components/admin/Admin.module.css';
import Dialog from '@/components/ui/Dialog/Dialog';
import { useCatalogItem } from '@/hooks/useAdminCatalog';
import catalogStyles from './AdminCatalog.module.css';
import OptionList from './OptionList';

const resolve = (value, context) => (typeof value === 'function' ? value(context) : value);

/** Agrupa campos consecutivos con la misma `row` para mostrarlos lado a lado (contenido neto y unidad base). */
function toBlocks(fields) {
    const blocks = [];
    fields.forEach((field) => {
        const last = blocks[blocks.length - 1];
        if (field.row && last && last[0].row === field.row) last.push(field);
        else blocks.push([field]);
    });
    return blocks;
}

/**
 * Formulario para crear un registro del catálogo o editar el que se recibe en `item`. Los campos salen de
 * la configuración de la entidad (catalogConfig). Al editar pide el detalle al backend para avisar, sin
 * bloquear, lo que puede romper un renombre (D6): scrapers que buscan la tienda por nombre, reglas del
 * procesador que dependen de una sección raíz o marcas que comparan las ofertas.
 *
 * @param {object} config - configuración de la entidad
 * @param {object} [item] - registro a editar; sin él, el formulario crea uno nuevo
 * @param {{sections: object[], leaves: object[], brands: object[]}} options - listas para los selects
 * @param {function} onClose
 * @param {function} onSaved - recibe { kind: 'created' | 'updated', item }
 */
export default function CatalogFormDialog({ config, item, options, onClose, onSaved }) {
    const isEdit = Boolean(item);
    const baseId = useId();

    const [values, setValues] = useState(() => config.initialValues(item));
    const [error, setError] = useState(null);
    const [submitting, setSubmitting] = useState(false);

    const { item: detail } = useCatalogItem(config.key, isEdit ? item.id : null);

    const canSubmit = !submitting
        && config.fields.every((field) => !field.required || String(values[field.name]).trim() !== '');

    // El aviso solo importa cuando el nombre realmente cambia
    const renamed = isEdit && values.name.trim() !== item.name;
    const warnings = renamed ? (detail?.renameWarnings ?? []) : [];

    const setValue = (name, value) => setValues((current) => ({ ...current, [name]: value }));

    const handleClose = () => {
        if (!submitting) onClose();
    };

    const handleSubmit = async (event) => {
        event.preventDefault();
        if (!canSubmit) return;

        setError(null);
        setSubmitting(true);
        try {
            const body = config.toBody(values);
            const saved = isEdit
                ? await updateCatalogItem(config.key, item.id, body)
                : await createCatalogItem(config.key, body);
            onSaved({ kind: isEdit ? 'updated' : 'created', item: saved });
        } catch (err) {
            // El backend explica el motivo (nombre repetido, sección inactiva, GTIN inválido...)
            setError(err.status === 401 ? 'Tu sesión expiró. Inicia sesión de nuevo.' : err.message);
            setSubmitting(false);
        }
    };

    const renderField = (field) => {
        const context = { options, item, values };
        const id = `${baseId}-${field.name}`;
        const disabled = submitting || Boolean(resolve(field.disabled, context));
        const hint = resolve(field.hint, context);

        return (
            <div key={field.name} className={styles.field}>
                <label className={styles.label} htmlFor={id}>{field.label}</label>
                {field.kind === 'select' ? (
                    <select
                        id={id}
                        className={styles.control}
                        value={values[field.name]}
                        onChange={(event) => setValue(field.name, event.target.value)}
                        disabled={disabled}
                        required={field.required}
                    >
                        <option value="">{field.emptyLabel ?? 'Selecciona'}</option>
                        <OptionList items={field.getOptions(context)} />
                    </select>
                ) : (
                    <input
                        id={id}
                        className={styles.control}
                        type={field.kind === 'number' ? 'number' : 'text'}
                        maxLength={field.maxLength}
                        inputMode={field.inputMode}
                        step={field.step}
                        min={field.min}
                        autoComplete="off"
                        value={values[field.name]}
                        onChange={(event) => setValue(field.name, event.target.value)}
                        disabled={disabled}
                        required={field.required}
                    />
                )}
                {hint && <span className={styles.hint}>{hint}</span>}
            </div>
        );
    };

    return (
        <Dialog
            title={isEdit ? `Editar ${config.singular}` : config.newLabel}
            subtitle={isEdit ? item.name : undefined}
            onClose={handleClose}
        >
            <form className={styles.form} onSubmit={handleSubmit}>
                {toBlocks(config.fields).map((block) => (block.length > 1
                    ? <div key={block[0].row} className={catalogStyles.fieldRow}>{block.map(renderField)}</div>
                    : renderField(block[0])))}

                {warnings.length > 0 && (
                    <div className={catalogStyles.warning} role="status">
                        {warnings.map((warning) => <p key={warning}>{warning}</p>)}
                    </div>
                )}

                {error && <div className={styles.formError} role="alert">{error}</div>}

                <div className={styles.dialogActions}>
                    <button type="button" className={styles.secondary} onClick={handleClose} disabled={submitting}>
                        Cancelar
                    </button>
                    <button type="submit" className={styles.primary} disabled={!canSubmit}>
                        {submitting ? 'Guardando...' : isEdit ? 'Guardar cambios' : `Crear ${config.singular}`}
                    </button>
                </div>
            </form>
        </Dialog>
    );
}