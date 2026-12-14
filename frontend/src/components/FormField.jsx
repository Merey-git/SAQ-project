import { useId } from 'react';

/**
 * Поля формы с подписью, подсказкой и ошибкой. Ошибка связана с полем через aria-describedby
 * и aria-invalid, поэтому её зачитывают экранные дикторы.
 */
function Field({ label, error, hint, required, children, id, className = '' }) {
  return (
    <div className={`field ${error ? 'field-invalid' : ''} ${className}`}>
      <label htmlFor={id}>
        {label}
        {required && <span className="required" aria-hidden="true"> *</span>}
      </label>
      {children}
      {hint && !error && <p className="field-hint" id={`${id}-hint`}>{hint}</p>}
      {error && <p className="field-error" id={`${id}-error`}>{error}</p>}
    </div>
  );
}

function describedBy(id, error, hint) {
  if (error) return `${id}-error`;
  if (hint) return `${id}-hint`;
  return undefined;
}

export function TextField({ label, error, hint, required, className, ...input }) {
  const id = useId();
  return (
    <Field label={label} error={error} hint={hint} required={required} id={id} className={className}>
      <input id={id} aria-invalid={Boolean(error)} aria-describedby={describedBy(id, error, hint)}
        aria-required={required || undefined} {...input} />
    </Field>
  );
}

export function TextArea({ label, error, hint, required, className, ...input }) {
  const id = useId();
  return (
    <Field label={label} error={error} hint={hint} required={required} id={id} className={className}>
      <textarea id={id} aria-invalid={Boolean(error)} aria-describedby={describedBy(id, error, hint)}
        aria-required={required || undefined} {...input} />
    </Field>
  );
}

export function SelectField({ label, error, hint, required, options, placeholder, className, ...select }) {
  const id = useId();
  return (
    <Field label={label} error={error} hint={hint} required={required} id={id} className={className}>
      <select id={id} aria-invalid={Boolean(error)} aria-describedby={describedBy(id, error, hint)}
        aria-required={required || undefined} {...select}>
        {placeholder !== undefined && <option value="">{placeholder}</option>}
        {Object.entries(options).map(([value, text]) => (
          <option key={value} value={value}>{text}</option>
        ))}
      </select>
    </Field>
  );
}
