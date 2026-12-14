import Button from './Button.jsx';
import Icon from './Icon.jsx';

/** Сообщение: error — role="alert" (зачитывается сразу), success/info — role="status". */
export function Alert({ type = 'info', title, children }) {
  return (
    <div className={`alert alert-${type}`} role={type === 'error' ? 'alert' : 'status'}>
      <Icon name={type === 'success' ? 'check' : type === 'error' ? 'alert' : 'info'} />
      <div>
        {title && <strong>{title}</strong>}
        {children && <div>{children}</div>}
      </div>
    </div>
  );
}

export function LoadingState({ text = 'Загрузка…' }) {
  return (
    <div className="state state-loading" role="status" aria-live="polite">
      <span className="spinner spinner-lg" aria-hidden="true" />
      <p>{text}</p>
    </div>
  );
}

export function EmptyState({ title, text, action }) {
  return (
    <div className="state state-empty">
      <Icon name="inbox" size={36} />
      <h2>{title}</h2>
      {text && <p>{text}</p>}
      {action}
    </div>
  );
}

export function ErrorState({ error, onRetry }) {
  return (
    <div className="state state-error" role="alert">
      <Icon name="alert" size={36} />
      <h2>Не удалось загрузить данные</h2>
      <p>{error?.message || 'Произошла ошибка'}</p>
      {error?.requestId && <p className="muted small">Код запроса: {error.requestId}</p>}
      {onRetry && <Button variant="secondary" onClick={onRetry}>Повторить</Button>}
    </div>
  );
}
