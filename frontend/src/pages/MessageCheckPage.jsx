import { useEffect, useState } from 'react';
import { messagesApi } from '../api/endpoints.js';
import AiAssessment from '../components/AiAssessment.jsx';
import Button from '../components/Button.jsx';
import { TextArea } from '../components/FormField.jsx';
import PageHeader from '../components/PageHeader.jsx';
import { Alert } from '../components/States.jsx';
import { useDocumentTitle } from '../hooks/useDocumentTitle.js';

export default function MessageCheckPage() {
  useDocumentTitle('Проверка SMS и переписки');
  const [text, setText] = useState('');
  const [result, setResult] = useState(null);
  const [info, setInfo] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    const controller = new AbortController();
    messagesApi.model(controller.signal).then(setInfo).catch(() => {});
    return () => controller.abort();
  }, []);

  const submit = async (event) => {
    event.preventDefault();
    setError(null);
    setResult(null);
    if (!text.trim()) { setError('Вставьте текст сообщения.'); return; }
    setBusy(true);
    try { setResult(await messagesApi.check(text.trim())); }
    catch (e) { setError(e.message); }
    finally { setBusy(false); }
  };

  return (
    <div className="container narrow">
      <PageHeader eyebrow="SMS и переписка" title="Проверьте подозрительное сообщение"
        description="Модель обучена с нуля на опубликованных текстах из казахстанских источников на русском и казахском." />
      <section className="card">
        <form onSubmit={submit}>
          <TextArea label="Текст сообщения" name="text" value={text}
            onChange={(event) => { setText(event.target.value); setResult(null); }}
            rows={7} maxLength={5000} required disabled={busy}
            hint="Вставьте одно сообщение. Уберите имена, номера счетов и другие личные данные. Текст не сохраняется в историю." />
          {error && <Alert type="error" title="Проверка не выполнена">{error}</Alert>}
          <Button type="submit" loading={busy}>{busy ? 'Проверяем…' : 'Проверить сообщение'}</Button>
        </form>
        <div aria-live="polite"><AiAssessment assessment={result} /></div>
      </section>
      <section className="card" style={{ marginTop: 20 }}>
        <h2>На каких данных обучена модель</h2>
        <p>Использованы опубликованные цитаты сообщений и уведомления из казахстанских СМИ и сайтов организаций.
          Метки взяты из исследовательского корпуса; это не выгрузка личных переписок и не база судебных решений.</p>
        <p><a href="https://github.com/itsaibarr/saq-bol/blob/main/CREDITS.md" target="_blank" rel="noreferrer">Источники корпуса Saq Bol</a></p>
        {info && <>
          <p>Обучение: {info.trainCount} текстов. Отложенный тест: {info.testCount} текстов.
            Синтетические примеры в этой модели не используются.</p>
          <p className="muted small">На тесте модель дала оценку для {info.metrics.assessed} из {info.metrics.total} текстов;
            для {info.metrics.abstained} данных оказалось недостаточно.
            Среди оценённых: пропущено подозрительных сообщений — {info.metrics.confusionMatrix.fn},
            ложных срабатываний — {info.metrics.confusionMatrix.fp}.</p>
        </>}
        <p className="muted small">Числа выше относятся к основной модели. Дополнительно проверяются фрагменты слов и опасные просьбы.
          В обучении обычные тексты представлены уведомлениями организаций. В личной переписке возможны ложные тревоги.
          Выборка небольшая и не представляет все сообщения жителей Казахстана.
          Даже низкая оценка не подтверждает безопасность. Реальные объявления Krisha.kz загружены отдельно,
          но не используются как «безопасные» примеры без проверки.</p>
      </section>
    </div>
  );
}
