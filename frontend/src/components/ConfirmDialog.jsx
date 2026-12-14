import { useEffect, useId, useRef } from 'react';
import Button from './Button.jsx';

/**
 * Модальное окно подтверждения. Фокус переходит на кнопку отмены, Escape закрывает окно,
 * Tab не выходит за пределы окна, после закрытия фокус возвращается на прежний элемент.
 */
export default function ConfirmDialog({ open, title, children, confirmText = 'Подтвердить', danger = false,
  loading = false, onConfirm, onCancel, confirmDisabled = false }) {
  const titleId = useId();
  const dialogRef = useRef(null);
  const cancelRef = useRef(null);

  useEffect(() => {
    if (!open) return undefined;
    const previous = document.activeElement;
    cancelRef.current?.focus();
    const onKey = (event) => {
      if (event.key === 'Escape' && !loading) onCancel();
      if (event.key === 'Tab' && dialogRef.current) {
        const focusable = dialogRef.current.querySelectorAll('button, [href], input, select, textarea');
        const list = [...focusable].filter((el) => !el.disabled);
        if (list.length === 0) return;
        const first = list[0];
        const last = list[list.length - 1];
        if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus(); }
        else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus(); }
      }
    };
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('keydown', onKey);
      previous?.focus?.();
    };
  }, [open, loading, onCancel]);

  if (!open) return null;
  return (
    <div className="modal-backdrop" onMouseDown={(e) => { if (e.target === e.currentTarget && !loading) onCancel(); }}>
      <div className="modal" role="dialog" aria-modal="true" aria-labelledby={titleId} ref={dialogRef}>
        <h2 id={titleId}>{title}</h2>
        <div className="modal-body">{children}</div>
        <div className="modal-actions">
          <button type="button" className="btn btn-secondary" ref={cancelRef} onClick={onCancel} disabled={loading}>
            Отмена
          </button>
          <Button variant={danger ? 'danger' : 'primary'} loading={loading} onClick={onConfirm}
            disabled={confirmDisabled}>
            {confirmText}
          </Button>
        </div>
      </div>
    </div>
  );
}
