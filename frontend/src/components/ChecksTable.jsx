import { CATEGORIES, signalName } from '../utils/dictionaries.js';
import { dateTime, money } from '../utils/format.js';
import { LevelBadge, MiniRuler } from './Badges.jsx';

/** Таблица проверок (используется в «Мои проверки» и в модерации). */
export default function ChecksTable({ checks }) {
  return (
    <table className="table">
      <caption className="visually-hidden">Проверки объявлений</caption>
      <thead>
        <tr>
          <th scope="col">Объявление</th>
          <th scope="col">Цена</th>
          <th scope="col">Риск</th>
          <th scope="col">Признаки</th>
          <th scope="col">Когда</th>
        </tr>
      </thead>
      <tbody>
        {checks.map((c) => (
          <tr key={c.id}>
            <td data-label="Объявление">
              <span className="row-title">{c.title}</span>
              <span className="muted small">{CATEGORIES[c.category]}{c.city ? ` · ${c.city}` : ''}</span>
            </td>
            <td data-label="Цена">{money(c.price)}</td>
            <td data-label="Риск"><MiniRuler score={c.score} /> <LevelBadge level={c.level} /></td>
            <td data-label="Признаки">
              {c.signals.length === 0 ? <span className="muted">нет</span> : (
                <ul className="tag-list">
                  {c.signals.map((s) => <li key={s} className="tag">{signalName(s)}</li>)}
                </ul>
              )}
            </td>
            <td data-label="Когда">{dateTime(c.checkedAt)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
