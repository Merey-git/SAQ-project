import { Link } from 'react-router-dom';
import { adminApi } from '../../api/endpoints.js';
import { ErrorState, LoadingState } from '../../components/States.jsx';
import { useAsync } from '../../hooks/useAsync.js';
import { useDocumentTitle } from '../../hooks/useDocumentTitle.js';
import { ROLES, STATUSES } from '../../utils/dictionaries.js';

export default function AdminDashboard() {
  useDocumentTitle('Администрирование');
  const { data, loading, error, reload } = useAsync((signal) => adminApi.summary(signal), []);
  if (loading && !data) return <LoadingState />;
  if (error) return <ErrorState error={error} onRetry={reload} />;
  return (
    <>
      <div className="kpis">
        <Link to="/admin/users" className="kpi card"><span className="kpi-value">{data.users}</span><span>пользователей</span></Link>
        <Link to="/moderation" className="kpi card"><span className="kpi-value">{data.reportsByStatus.NEW}</span><span>жалоб ждут модерации</span></Link>
        <Link to="/admin/phrases" className="kpi card"><span className="kpi-value">{data.phrases}</span><span>фраз в словаре</span></Link>
        <Link to="/admin/prices" className="kpi card"><span className="kpi-value">{data.marketPrices}</span><span>рыночных цен</span></Link>
      </div>
      <div className="grid-2">
        <section className="card">
          <h2>Пользователи по ролям</h2>
          <dl className="facts">
            {Object.entries(data.usersByRole).map(([role, count]) => (
              <div key={role}><dt>{ROLES[role]}</dt><dd>{count}</dd></div>
            ))}
          </dl>
        </section>
        <section className="card">
          <h2>Жалобы по статусам</h2>
          <dl className="facts">
            {Object.entries(data.reportsByStatus).map(([status, count]) => (
              <div key={status}><dt>{STATUSES[status]}</dt><dd>{count}</dd></div>
            ))}
          </dl>
        </section>
      </div>
    </>
  );
}
