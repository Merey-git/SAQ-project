import { LEVELS } from '../utils/dictionaries.js';

/** Крупная шкала риска с отметками порогов 30 и 60. */
export default function RiskMeter({ score, level }) {
  return (
    <div className={`risk-meter level-${level}`}>
      <div className="risk-meter-head">
        <span className="risk-score">{score}</span>
        <span className="risk-of">/ 100</span>
        <span className="risk-title">{LEVELS[level]?.title}</span>
      </div>
      <div className="risk-scale" role="meter" aria-valuemin={0} aria-valuemax={100} aria-valuenow={score}
        aria-label="Оценка риска">
        <span className="risk-fill" style={{ width: `${score}%` }} />
        <span className="risk-tick" style={{ left: '30%' }} aria-hidden="true" />
        <span className="risk-tick" style={{ left: '60%' }} aria-hidden="true" />
      </div>
      <div className="risk-legend" aria-hidden="true">
        <span>0 низкий</span><span>30 средний</span><span>60 высокий</span><span>100</span>
      </div>
    </div>
  );
}
