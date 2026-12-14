import { checksApi } from '../api/endpoints.js';
import PageHeader from '../components/PageHeader.jsx';
import { ErrorState, LoadingState } from '../components/States.jsx';
import { useAsync } from '../hooks/useAsync.js';
import { useDocumentTitle } from '../hooks/useDocumentTitle.js';
import { CATEGORIES, LEVELS } from '../utils/dictionaries.js';
import { percent } from '../utils/format.js';

function Bar({ label, value, max, className }) {
  const width = max ? Math.round((value / max) * 100) : 0;
  return (
    <div className="bar-row">
      <span className="bar-label">{label}</span>
      <span className="bar-track"><span className={`bar-fill ${className || ''}`} style={{ width: `${width}%` }} /></span>
      <span className="bar-value">{value}</span>
    </div>
  );
}

/** Публичная статистика проверок и качество правил на размеченном датасете. */
export default function StatsPage() {
  useDocumentTitle('Статистика');
  const stats = useAsync((signal) => checksApi.stats(signal), []);
  const evaluation = useAsync((signal) => checksApi.evaluation(signal), []);

  if (stats.loading && !stats.data) return <div className="container"><LoadingState /></div>;
  if (stats.error) return <div className="container"><ErrorState error={stats.error} onRetry={stats.reload} /></div>;

  const s = stats.data;
  const maxLevel = Math.max(...Object.values(s.byLevel), 1);
  const maxCategory = Math.max(...s.byCategory.map((c) => c.checks), 1);

  return (
    <div className="container">
      <PageHeader title="Статистика" description="Сводка по всем проверкам объявлений в системе." />
      <div className="kpis">
        <div className="kpi card"><span className="kpi-value">{s.totalChecks}</span><span>проверок</span></div>
        <div className="kpi card"><span className="kpi-value">{s.byLevel.HIGH ?? 0}</span><span>с высоким риском</span></div>
        <div className="kpi card"><span className="kpi-value">{s.confirmedReports}</span><span>подтверждённых жалоб</span></div>
        <div className="kpi card"><span className="kpi-value">{s.activeRules.length}</span><span>активных правил</span></div>
      </div>
      <div className="grid-2">
        <section className="card">
          <h2>По уровню риска</h2>
          {Object.entries(LEVELS).map(([key, level]) => (
            <Bar key={key} label={level.name} value={s.byLevel[key] ?? 0} max={maxLevel} className={`level-${key}`} />
          ))}
        </section>
        <section className="card">
          <h2>По категориям</h2>
          {s.byCategory.length === 0 ? <p className="muted">Нет данных</p> : s.byCategory.map((c) => (
            <Bar key={c.category} label={`${CATEGORIES[c.category] ?? c.category} (ср. ${c.avgScore})`}
              value={c.checks} max={maxCategory} />
          ))}
        </section>
      </div>
      <section className="card">
        <h2>Качество правил на размеченном датасете</h2>
        {evaluation.loading && !evaluation.data && <LoadingState text="Считаем метрики…" />}
        {evaluation.error && <ErrorState error={evaluation.error} onRetry={evaluation.reload} />}
        {evaluation.data && (
          <>
            <div className="kpis">
              <div className="kpi"><span className="kpi-value">{percent(evaluation.data.precision)}</span><span>Precision</span></div>
              <div className="kpi"><span className="kpi-value">{percent(evaluation.data.recall)}</span><span>Recall</span></div>
              <div className="kpi"><span className="kpi-value">{percent(evaluation.data.f1)}</span><span>F1</span></div>
              <div className="kpi"><span className="kpi-value">{evaluation.data.total}</span><span>объявлений</span></div>
            </div>
            <p className="muted small">
              Порог «мошенничество»: оценка ≥ {evaluation.data.threshold}. Это отдельный тест правил на синтетических объявлениях.
              Результаты модели на опубликованных казахстанских текстах показаны в разделе <a href="/messages">«SMS и переписка»</a>.
            </p>
          </>
        )}
      </section>
    </div>
  );
}
