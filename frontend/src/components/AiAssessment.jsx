import { useId } from 'react';
import MarketEstimate from './MarketEstimate.jsx';
import { Alert } from './States.jsx';

export default function AiAssessment({ assessment, title = 'ИИ-проверка · модель сообщений Казахстана' }) {
  const titleId = useId();
  if (!assessment) return null;
  const { model, nextSteps, limitation, disagreement, warning, subwordAlert } = assessment;
  return (
    <section className="ai-assessment" aria-labelledby={titleId}>
      <h3 id={titleId}>{title}</h3>
      {warning && <Alert type={warning.weight >= 60 ? 'error' : 'info'}
        title={warning.weight >= 60 ? 'Опасный запрос кода' : 'Проверьте запрос отправителя'}>
        {warning.reason}
      </Alert>}
      {subwordAlert && !warning && <Alert title="Есть сходство с подозрительными сообщениями">
        Дополнительная модель нашла похожие фрагменты слов. Проверьте отправителя и содержание просьбы.
      </Alert>}
      {warning || subwordAlert ? (
        <details>
          <summary>Почему сработало предупреждение</summary>
          {warning && <p>Сработало правило проверки текста. Оно действует независимо от балла модели.</p>}
          {subwordAlert && <p>Модель по фрагментам слов сравнила текст с двумя группами примеров. Текст ближе к подозрительным сообщениям. Ошибки возможны.</p>}
          <p>{model.score == null ? 'Модели недостаточно данных.' : 'Отдельная оценка модели — ' + Math.round(model.score) + ' / 100.'}</p>
        </details>
      ) : model.score == null ? (
        <p>Недостаточно данных для оценки моделью. Добавьте подробный текст.</p>
      ) : model.score >= 40 && model.score <= 60 ? (
        <div>
          <strong>Неоднозначная оценка</strong>
          <p>Балл близок к порогу срабатывания. Уточните контекст и проверьте отправителя.</p>
          <details>
            <summary>Показать балл модели</summary>
            <p>{Math.round(model.score)} / 100</p>
          </details>
        </div>
      ) : (
        <p><strong>{Math.round(model.score)} / 100</strong> — оценка обученной модели</p>
      )}
      <p className="muted small">{limitation}</p>
      {disagreement && !warning && <p role="status">Вывод модели отличается от проверки по правилам. Проверьте объявление вручную.</p>}
      {model.contributions.length > 0 && (
        <details>
          <summary>Что повлияло на оценку основной модели</summary>
          <p className="muted small">Слова и сочетания из текста, а не доказательства мошенничества.</p>
          <ul>{model.contributions.map((item) => (
            <li key={item.term}>«{item.term}» — {item.value > 0 ? 'повышает' : 'снижает'} оценку</li>
          ))}</ul>
          <p className="muted small">Знакомые слова: {Math.round(model.vocabularyCoverage * 100)}%.
            Обучение: {model.trainCount} примеров; тестовая выборка: {model.testCount}.
            Версия: {model.modelVersion}.</p>
        </details>
      )}
      <h4>Что проверить дальше</h4>
      <ul>{nextSteps.map((step) => <li key={step}>{step}</li>)}</ul>
      <MarketEstimate market={assessment.market} />
    </section>
  );
}
