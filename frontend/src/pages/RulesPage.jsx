import PageHeader from '../components/PageHeader.jsx';
import { useDocumentTitle } from '../hooks/useDocumentTitle.js';
import { SIGNALS } from '../utils/dictionaries.js';

/** Объяснение, как считается риск: правила, веса и формула. */
export default function RulesPage() {
  useDocumentTitle('Как работает проверка');
  const groups = Object.entries(SIGNALS).reduce((acc, [code, s]) => {
    (acc[s.group] ||= []).push({ code, ...s });
    return acc;
  }, {});

  return (
    <div className="container">
      <PageHeader title="Как Saq оценивает риск"
        description="Каждое правило независимо ищет один признак мошенничества. Найденные признаки объединяются в оценку от 0 до 100." />
      <section className="card">
        <h2>Обучаемая модель сообщений</h2>
        <p>В разделе <a href="/messages">«SMS и переписка»</a> работает собственный текстовый классификатор,
          обученный с нуля на опубликованных сообщениях из казахстанских источников.
          Там указаны происхождение данных и результаты отложенного теста.</p>
        <p className="muted">Для объявлений вывод модели — дополнительная экспериментальная оценка:
          её качество на объявлениях не проверено. Оценка по правилам рассчитывается отдельно по формуле ниже.</p>
        <p>Для автомобилей доступно сравнение с историческими ценами Kolesa.kz за 2025 год.
          Оно обучено на объявлениях с ценами и не определяет, является ли продавец мошенником.
          Для сравнения укажите марку, модель и год в поле «Сегмент», например toyota-camry-2018.</p>
      </section>
      <section className="card formula">
        <h2>Формула</h2>
        <p><code>риск = 1 − (1 − w₁/100) × (1 − w₂/100) × …</code></p>
        <p className="muted">
          Один слабый признак не делает объявление опасным, а несколько независимых усиливают друг друга.
          0–29 — низкий риск, 30–59 — средний, 60–100 — высокий.
        </p>
      </section>
      {Object.entries(groups).map(([group, rules]) => (
        <section key={group} className="card">
          <h2>{group}</h2>
          <ul className="rules-list">
            {rules.map((r) => (
              <li key={r.code}>
                <div>
                  <strong>{r.name}</strong>
                  <p className="muted">{r.desc}</p>
                </div>
                <span className="badge">вес {r.weight}</span>
              </li>
            ))}
          </ul>
        </section>
      ))}
    </div>
  );
}
