import { plural } from '../utils/format.js';

/** Пагинация: номер страницы с нуля, как в API. */
export default function Pagination({ page, totalPages, totalElements, onChange }) {
  if (!totalElements) return null;
  return (
    <nav className="pagination" aria-label="Страницы списка">
      <span className="muted">
        {totalElements} {plural(totalElements, 'запись', 'записи', 'записей')}
      </span>
      <div className="pagination-controls">
        <button type="button" className="btn btn-secondary btn-sm" onClick={() => onChange(page - 1)}
          disabled={page <= 0}>
          ← Назад
        </button>
        <span aria-live="polite">Страница {page + 1} из {Math.max(totalPages, 1)}</span>
        <button type="button" className="btn btn-secondary btn-sm" onClick={() => onChange(page + 1)}
          disabled={page + 1 >= totalPages}>
          Вперёд →
        </button>
      </div>
    </nav>
  );
}
