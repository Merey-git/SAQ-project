import Icon from './Icon.jsx';

/** Кнопка с вариантами оформления и состоянием загрузки (кнопка блокируется, пока идёт запрос). */
export default function Button({ variant = 'primary', loading = false, icon, children, className = '',
  type = 'button', disabled, ...rest }) {
  return (
    <button type={type} className={`btn btn-${variant} ${className}`} disabled={disabled || loading}
      aria-busy={loading || undefined} {...rest}>
      {loading ? <span className="spinner" aria-hidden="true" /> : icon && <Icon name={icon} />}
      <span>{children}</span>
    </button>
  );
}
