import { LEVELS, ROLES, STATUSES } from '../utils/dictionaries.js';

export function LevelBadge({ level }) {
  if (!level) return <span className="badge">—</span>;
  return <span className={`badge level-${level}`}>{LEVELS[level]?.name ?? level}</span>;
}

export function StatusBadge({ status }) {
  return <span className={`badge status-${status}`}>{STATUSES[status] ?? status}</span>;
}

export function RoleBadge({ role }) {
  return <span className={`badge role-${role}`}>{ROLES[role] ?? role}</span>;
}

/** Компактная шкала риска 0–100 для таблиц. */
export function MiniRuler({ score }) {
  if (score === null || score === undefined) return <span className="muted">—</span>;
  return (
    <span className="mini-ruler" role="img" aria-label={`Риск ${score} из 100`}>
      <b>{score}</b>
      <i style={{ '--x': `${score}%` }} />
    </span>
  );
}
