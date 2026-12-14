import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { reportsApi } from '../api/endpoints.js';
import { useAuth } from '../auth/AuthContext.jsx';
import { LevelBadge, MiniRuler, StatusBadge } from '../components/Badges.jsx';
import Icon from '../components/Icon.jsx';
import PageHeader from '../components/PageHeader.jsx';
import Pagination from '../components/Pagination.jsx';
import { EmptyState, ErrorState, LoadingState } from '../components/States.jsx';
import { DEFAULT_PAGE_SIZE } from '../config.js';
import { useAsync } from '../hooks/useAsync.js';
import { useDocumentTitle } from '../hooks/useDocumentTitle.js';
import { CATEGORIES, STATUSES } from '../utils/dictionaries.js';
import { ago, money } from '../utils/format.js';

const SORTS = {
  'createdAt,desc': 'Сначала новые',
  'createdAt,asc': 'Сначала старые',
  'riskScore,desc': 'Риск: по убыванию',
  'title,asc': 'По названию'
};

/** Список жалоб: поиск, фильтры, сортировка и пагинация. Параметры хранятся в адресе страницы. */
export default function ReportsPage() {
  useDocumentTitle('Жалобы');
  const { hasRole } = useAuth();
  const [params, setParams] = useSearchParams();
  const q = params.get('q') || '';
  const status = params.get('status') || '';
  const category = params.get('category') || '';
  const mine = params.get('mine') === 'true';
  const sort = params.get('sort') || 'createdAt,desc';
  const page = Number(params.get('page') || 0);
  const [search, setSearch] = useState(q);

  // поиск отправляется через 400 мс после окончания ввода
  useEffect(() => {
    const timer = setTimeout(() => { if (search !== q) setParam('q', search); }, 400);
    return () => clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [search]);

  const { data, loading, error, reload } = useAsync(
    (signal) => reportsApi.list({ q, status, category, mine: mine || undefined, sort, page,
      size: DEFAULT_PAGE_SIZE }, signal),
    [q, status, category, mine, sort, page]
  );

  function setParam(key, value) {
    const next = new URLSearchParams(params);
    if (value === '' || value === false || value === null) next.delete(key);
    else next.set(key, value);
    if (key !== 'page') next.delete('page');
    setParams(next);
  }

  const filtered = q || status || category || mine;

  return (
    <div className="container">
      <PageHeader title="Жалобы на объявления"
        description={hasRole('MODERATOR', 'ADMIN')
          ? 'Все жалобы пользователей.'
          : 'Подтверждённые модератором жалобы и ваши собственные.'}
        actions={<Link className="btn btn-primary" to="/reports/new"><Icon name="plus" /> <span>Новая жалоба</span></Link>} />

      <form className="filters card" role="search" onSubmit={(e) => { e.preventDefault(); setParam('q', search); }}>
        <div className="field grow">
          <label htmlFor="report-search">Поиск</label>
          <input id="report-search" type="search" value={search} placeholder="Заголовок, описание или город"
            onChange={(e) => setSearch(e.target.value)} />
        </div>
        <div className="field">
          <label htmlFor="report-status">Статус</label>
          <select id="report-status" value={status} onChange={(e) => setParam('status', e.target.value)}>
            <option value="">Все</option>
            {Object.entries(STATUSES).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </div>
        <div className="field">
          <label htmlFor="report-category">Категория</label>
          <select id="report-category" value={category} onChange={(e) => setParam('category', e.target.value)}>
            <option value="">Все</option>
            {Object.entries(CATEGORIES).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </div>
        <div className="field">
          <label htmlFor="report-sort">Сортировка</label>
          <select id="report-sort" value={sort} onChange={(e) => setParam('sort', e.target.value)}>
            {Object.entries(SORTS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </div>
        <label className="checkbox">
          <input type="checkbox" checked={mine} onChange={(e) => setParam('mine', e.target.checked)} />
          <span>Только мои</span>
        </label>
      </form>

      {loading && !data && <LoadingState text="Загружаем жалобы…" />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && !error && (data.content.length === 0 ? (
        <EmptyState title={filtered ? 'Ничего не найдено' : 'Жалоб пока нет'}
          text={filtered ? 'Попробуйте изменить условия поиска.' : 'Создайте первую жалобу на подозрительное объявление.'}
          action={filtered
            ? <button type="button" className="btn btn-secondary" onClick={() => { setSearch(''); setParams({}); }}>Сбросить фильтры</button>
            : <Link className="btn btn-primary" to="/reports/new">Новая жалоба</Link>} />
      ) : (
        <div className={loading ? 'is-refreshing' : ''} aria-busy={loading}>
          <table className="table">
            <caption className="visually-hidden">Список жалоб</caption>
            <thead>
              <tr>
                <th scope="col">Объявление</th>
                <th scope="col">Категория</th>
                <th scope="col">Цена</th>
                <th scope="col">Риск</th>
                <th scope="col">Статус</th>
                <th scope="col">Создана</th>
              </tr>
            </thead>
            <tbody>
              {data.content.map((r) => (
                <tr key={r.id}>
                  <td data-label="Объявление">
                    <Link to={`/reports/${r.id}`} className="row-title">{r.title}</Link>
                    <span className="muted small">{r.city} · {r.author?.fullName}</span>
                  </td>
                  <td data-label="Категория">{CATEGORIES[r.category]}</td>
                  <td data-label="Цена">{money(r.price)}</td>
                  <td data-label="Риск"><MiniRuler score={r.riskScore} /> <LevelBadge level={r.riskLevel} /></td>
                  <td data-label="Статус"><StatusBadge status={r.status} /></td>
                  <td data-label="Создана">{ago(r.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements}
            onChange={(p) => setParam('page', String(p))} />
        </div>
      ))}
    </div>
  );
}
