import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { reportsApi } from '../api/endpoints.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { LevelBadge, StatusBadge } from '../components/Badges.jsx';
import ConfirmDialog from '../components/ConfirmDialog.jsx';
import Icon from '../components/Icon.jsx';
import ModerationPanel from '../components/ModerationPanel.jsx';
import RiskMeter from '../components/RiskMeter.jsx';
import { ErrorState, LoadingState } from '../components/States.jsx';
import { useToast } from '../components/Toast.jsx';
import { useAsync } from '../hooks/useAsync.js';
import { useDocumentTitle } from '../hooks/useDocumentTitle.js';
import { CATEGORIES } from '../utils/dictionaries.js';
import { dateTime, money } from '../utils/format.js';

export default function ReportDetailsPage() {
  const { id } = useParams();
  const { hasRole } = useAuth();
  const navigate = useNavigate();
  const toast = useToast();
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const { data: report, loading, error, reload } = useAsync((signal) => reportsApi.get(id, signal), [id]);
  useDocumentTitle(report ? report.title : 'Жалоба');

  const onDelete = async () => {
    setDeleting(true);
    try {
      await reportsApi.remove(id);
      toast.success('Жалоба удалена');
      navigate('/reports', { replace: true });
    } catch (e) {
      toast.error(e.message);
      setDeleting(false);
      setConfirmOpen(false);
    }
  };

  if (loading && !report) return <div className="container"><LoadingState /></div>;
  if (error) {
    return (
      <div className="container">
        <Link to="/reports" className="back-link">← К списку</Link>
        <ErrorState error={error} onRetry={error.status === 404 ? undefined : reload} />
      </div>
    );
  }

  return (
    <div className="container">
      <Link to="/reports" className="back-link">← К списку жалоб</Link>
      <article className="details">
        <header className="page-header">
          <div>
            <p className="eyebrow">Жалоба №{report.id} · {CATEGORIES[report.category]}</p>
            <h1>{report.title}</h1>
            <p className="page-description"><StatusBadge status={report.status} /></p>
          </div>
          <div className="page-actions">
            {report.canEdit && (
              <Link className="btn btn-secondary" to={`/reports/${report.id}/edit`}>
                <Icon name="edit" /> <span>Изменить</span>
              </Link>
            )}
            {report.canDelete && (
              <button type="button" className="btn btn-danger" onClick={() => setConfirmOpen(true)}>
                <Icon name="trash" /> <span>Удалить</span>
              </button>
            )}
          </div>
        </header>

        <div className="details-grid">
          <section className="card">
            <h2>Описание</h2>
            <p className="pre-line">{report.description}</p>
            <dl className="facts">
              <div><dt>Город</dt><dd>{report.city}</dd></div>
              <div><dt>Цена</dt><dd>{money(report.price)}</dd></div>
              <div><dt>Телефон продавца</dt><dd>{report.phoneMasked || '—'}</dd></div>
              <div>
                <dt>Ссылка</dt>
                <dd>{report.sourceUrl
                  ? <a href={report.sourceUrl} target="_blank" rel="noopener noreferrer nofollow">Открыть объявление</a>
                  : '—'}</dd>
              </div>
              <div><dt>Автор</dt><dd>{report.author?.fullName}</dd></div>
              <div><dt>Создана</dt><dd>{dateTime(report.createdAt)}</dd></div>
              <div><dt>Изменена</dt><dd>{dateTime(report.updatedAt)}</dd></div>
            </dl>
          </section>
          <aside className="stack">
            <section className="card">
              <h2>Оценка риска <LevelBadge level={report.riskLevel} /></h2>
              {report.riskScore !== null && report.riskScore !== undefined
                ? <RiskMeter score={report.riskScore} level={report.riskLevel} />
                : <p className="muted">Не рассчитана</p>}
              <p className="muted small">Рассчитана теми же правилами, что и проверка объявлений.</p>
            </section>
            {(report.moderator || report.moderatorComment) && (
              <section className="card">
                <h2>Решение модератора</h2>
                <p>{report.moderatorComment || 'Без комментария'}</p>
                {report.moderator && <p className="muted small">{report.moderator.fullName}</p>}
              </section>
            )}
            {hasRole('MODERATOR', 'ADMIN') && <ModerationPanel report={report} onDone={reload} />}
          </aside>
        </div>
      </article>

      <ConfirmDialog open={confirmOpen} title="Удалить жалобу?" danger confirmText="Удалить" loading={deleting}
        onConfirm={onDelete} onCancel={() => setConfirmOpen(false)}>
        <p>Жалоба «{report.title}» будет удалена без возможности восстановления.</p>
      </ConfirmDialog>
    </div>
  );
}
