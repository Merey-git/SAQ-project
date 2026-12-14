import { useState } from 'react';
import { Link } from 'react-router-dom';
import { checksApi, reportsApi } from '../api/endpoints.js';
import { LevelBadge, MiniRuler } from '../components/Badges.jsx';
import ChecksTable from '../components/ChecksTable.jsx';
import ModerationPanel from '../components/ModerationPanel.jsx';
import PageHeader from '../components/PageHeader.jsx';
import Pagination from '../components/Pagination.jsx';
import { EmptyState, ErrorState, LoadingState } from '../components/States.jsx';
import { DEFAULT_PAGE_SIZE } from '../config.js';
import { useAsync } from '../hooks/useAsync.js';
import { useDocumentTitle } from '../hooks/useDocumentTitle.js';
import { CATEGORIES, LEVELS } from '../utils/dictionaries.js';
import { ago, money } from '../utils/format.js';

function Queue() {
  const [page, setPage] = useState(0);
  const { data, loading, error, reload } = useAsync(
    (signal) => reportsApi.list({ status: 'NEW', sort: 'createdAt,asc', page, size: DEFAULT_PAGE_SIZE }, signal),
    [page]);

  if (loading && !data) return <LoadingState text="Загружаем очередь…" />;
  if (error) return <ErrorState error={error} onRetry={reload} />;
  if (data.content.length === 0) {
    return <EmptyState title="Очередь пуста" text="Все жалобы рассмотрены." />;
  }
  return (
    <>
      <ul className="queue">
        {data.content.map((r) => (
          <li key={r.id} className="card queue-item">
            <div className="queue-head">
              <div>
                <Link to={`/reports/${r.id}`} className="row-title">{r.title}</Link>
                <p className="muted small">
                  {CATEGORIES[r.category]} · {r.city} · {money(r.price)} · {r.author?.fullName} · {ago(r.createdAt)}
                </p>
              </div>
              <span><MiniRuler score={r.riskScore} /> <LevelBadge level={r.riskLevel} /></span>
            </div>
            <p className="pre-line">{r.description}</p>
            <ModerationPanel report={r} onDone={reload} compact />
          </li>
        ))}
      </ul>
      <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onChange={setPage} />
    </>
  );
}

function AllChecks() {
  const [page, setPage] = useState(0);
  const [level, setLevel] = useState('');
  const { data, loading, error, reload } = useAsync(
    (signal) => checksApi.all({ level, page, size: DEFAULT_PAGE_SIZE }, signal), [level, page]);

  return (
    <>
      <div className="filters card">
        <div className="field">
          <label htmlFor="checks-level">Уровень риска</label>
          <select id="checks-level" value={level} onChange={(e) => { setLevel(e.target.value); setPage(0); }}>
            <option value="">Все</option>
            {Object.entries(LEVELS).map(([k, v]) => <option key={k} value={k}>{v.name}</option>)}
          </select>
        </div>
      </div>
      {loading && !data && <LoadingState />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && !error && (data.content.length === 0
        ? <EmptyState title="Проверок нет" text="С выбранным фильтром ничего не найдено." />
        : (
          <>
            <ChecksTable checks={data.content} />
            <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements}
              onChange={setPage} />
          </>
        ))}
    </>
  );
}

/** Раздел модератора: очередь новых жалоб и все проверки объявлений. */
export default function ModerationPage() {
  useDocumentTitle('Модерация');
  const [tab, setTab] = useState('queue');
  return (
    <div className="container">
      <PageHeader title="Модерация" description="Рассмотрите новые жалобы. Подтверждённые жалобы видны всем и усиливают проверку." />
      <div className="tabs" role="tablist" aria-label="Разделы модерации">
        <button type="button" role="tab" className="tab" aria-selected={tab === 'queue'} onClick={() => setTab('queue')}>
          Очередь жалоб
        </button>
        <button type="button" role="tab" className="tab" aria-selected={tab === 'checks'} onClick={() => setTab('checks')}>
          Все проверки
        </button>
      </div>
      {tab === 'queue' ? <Queue /> : <AllChecks />}
    </div>
  );
}
