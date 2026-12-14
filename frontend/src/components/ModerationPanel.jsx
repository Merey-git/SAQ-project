import { useState } from 'react';
import { reportsApi } from '../api/endpoints.js';
import Button from './Button.jsx';
import { TextArea } from './FormField.jsx';
import { useToast } from './Toast.jsx';

/** Панель решения по жалобе для модератора и администратора. */
export default function ModerationPanel({ report, onDone, compact = false }) {
  const toast = useToast();
  const [comment, setComment] = useState(report.moderatorComment || '');
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(null);

  const decide = async (status) => {
    if (status === 'REJECTED' && !comment.trim()) {
      setError('Укажите причину отклонения');
      return;
    }
    setError(null);
    setBusy(status);
    try {
      await reportsApi.moderate(report.id, { status, comment: comment.trim() || null });
      toast.success(status === 'CONFIRMED' ? 'Жалоба подтверждена' : status === 'REJECTED'
        ? 'Жалоба отклонена' : 'Жалоба возвращена на рассмотрение');
      onDone?.();
    } catch (e) {
      setError(e.fieldErrors?.comment || e.message);
    } finally {
      setBusy(null);
    }
  };

  return (
    <section className={compact ? 'moderation compact' : 'card moderation'} aria-label={`Модерация жалобы ${report.id}`}>
      {!compact && <h2>Модерация</h2>}
      <TextArea label="Комментарий модератора" value={comment} onChange={(e) => { setComment(e.target.value); setError(null); }}
        rows={compact ? 2 : 3} maxLength={500} error={error} hint="Обязателен при отклонении" />
      <div className="form-actions">
        {report.status !== 'CONFIRMED' && (
          <Button variant="primary" icon="check" loading={busy === 'CONFIRMED'} disabled={Boolean(busy)}
            onClick={() => decide('CONFIRMED')}>Подтвердить</Button>
        )}
        {report.status !== 'REJECTED' && (
          <Button variant="danger" loading={busy === 'REJECTED'} disabled={Boolean(busy)}
            onClick={() => decide('REJECTED')}>Отклонить</Button>
        )}
        {report.status !== 'NEW' && (
          <Button variant="secondary" loading={busy === 'NEW'} disabled={Boolean(busy)}
            onClick={() => decide('NEW')}>Вернуть в очередь</Button>
        )}
      </div>
    </section>
  );
}
