import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { checksApi, messagesApi } from '../api/endpoints.js';
import { useAuth } from '../auth/AuthContext.jsx';
import Button from '../components/Button.jsx';
import { SelectField, TextArea, TextField } from '../components/FormField.jsx';
import PageHeader from '../components/PageHeader.jsx';
import RiskMeter from '../components/RiskMeter.jsx';
import AiAssessment from '../components/AiAssessment.jsx';
import { Alert } from '../components/States.jsx';
import { useDocumentTitle } from '../hooks/useDocumentTitle.js';
import { CATEGORIES, EXAMPLES, SIGNALS, signalName } from '../utils/dictionaries.js';
import { hasErrors, validateCheck, validateCheckUrl } from '../utils/validation.js';

const EMPTY = {
  category: 'RENTAL', segment: '', title: '', description: '', price: '', city: '',
  sellerAccountAgeDays: '', sellerActiveListings: '', phone: '', imageUrls: ''
};

const toNumberOrNull = (v) => (v === '' ? null : Number(v));

function toPayload(form) {
  return {
    category: form.category,
    segment: form.segment.trim() || null,
    title: form.title.trim(),
    description: form.description.trim(),
    price: Number(form.price),
    city: form.city.trim() || null,
    sellerAccountAgeDays: toNumberOrNull(form.sellerAccountAgeDays),
    sellerActiveListings: toNumberOrNull(form.sellerActiveListings),
    phone: form.phone.trim() || null,
    imageUrls: form.imageUrls.split(/\s+/).filter(Boolean),
    sourceUrl: form.sourceUrl || null
  };
}

/** Главная страница: проверка объявления по данным или по ссылке. Доступна без входа. */
export default function CheckPage() {
  useDocumentTitle('Проверка объявления');
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const [mode, setMode] = useState('url');
  const [form, setForm] = useState(EMPTY);
  const [urlForm, setUrlForm] = useState({ url: '', category: 'RENTAL' });
  const [errors, setErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);
  const [serverError, setServerError] = useState(null);
  const [result, setResult] = useState(null);
  const [checkedListing, setCheckedListing] = useState(null);
  const [chat, setChat] = useState('');
  const [chatResult, setChatResult] = useState(null);
  const [chatError, setChatError] = useState(null);
  const chatWarning = chatResult?.warning || chatResult?.subwordAlert || chatResult?.model.score > 60;
  const chatUncertain = chatError || (chatResult && (chatResult.model.score == null || chatResult.model.score >= 40));

  const clearResults = () => {
    setResult(null);
    setServerError(null);
    setChatResult(null);
    setChatError(null);
  };

  const update = (setter) => (event) => {
    const { name, value } = event.target;
    setter((prev) => ({ ...prev, [name]: value }));
    setErrors((prev) => ({ ...prev, [name]: undefined }));
    clearResults();
  };

  const submit = async (event) => {
    event.preventDefault();
    const clientErrors = mode === 'manual' ? validateCheck(form) : validateCheckUrl(urlForm);
    setErrors(clientErrors);
    clearResults();
    if (hasErrors(clientErrors)) return;

    setSubmitting(true);
    try {
      // Chat must never enter the persistent listing, report prefill or training export.
      const listing = mode === 'manual'
        ? checksApi.check(toPayload(form))
        : checksApi.checkByUrl({ url: urlForm.url.trim(), category: urlForm.category });
      const message = chat.trim() ? messagesApi.check(chat.trim()).then(setChatResult)
        .catch(error => setChatError(error.message || 'Сервис сообщений недоступен.')) : null;
      const [outcome] = await Promise.allSettled([listing, message]);
      if (outcome.status === 'fulfilled') {
        setResult(outcome.value);
        setCheckedListing(mode === 'manual' ? form : outcome.value.extractedListing);
      } else {
        setErrors(outcome.reason.fieldErrors || {});
        setServerError(outcome.reason.message);
      }
      requestAnimationFrame(() => document.getElementById('result')?.focus());
    } finally {
      setSubmitting(false);
    }
  };

  const fillExample = (key) => {
    setMode('manual');
    setForm({ ...EMPTY, ...EXAMPLES[key] });
    setErrors({});
    setChat('');
    clearResults();
  };

  const reportFromCheck = () => {
    navigate('/reports/new', {
      state: {
        prefill: {
          title: checkedListing?.title || '',
          category: checkedListing?.category || 'RENTAL',
          city: checkedListing?.city || '',
          price: checkedListing?.price || '',
          description: checkedListing?.description || '',
          phone: checkedListing?.phone || '',
          sourceUrl: checkedListing?.sourceUrl || ''
        }
      }
    });
  };

  const editExtracted = () => {
    const listing = result.extractedListing;
    setForm({ ...EMPTY, ...Object.fromEntries(Object.entries(listing).map(([key, value]) => [key, value ?? ''])),
      imageUrls: (listing.imageUrls || []).join('\n') });
    setMode('manual');
    clearResults();
    setErrors({});
  };

  const saveForReview = (event) => {
    event.preventDefault();
    const fields = new FormData(event.currentTarget);
    const sample = { schemaVersion: 1, collectedAt: new Date().toISOString(),
      listing: { title: checkedListing.title, description: checkedListing.description,
        category: checkedListing.category, price: checkedListing.price,
        sourceUrl: checkedListing.sourceUrl?.split(/[?#]/)[0] || '' },
      review: { status: 'PENDING', label: null, reportedOutcome: fields.get('reportedOutcome'),
        reportId: fields.get('reportId'), country: null, countryVerified: false, language: '', outcome: '',
        evidenceReference: '', evidenceKind: '', reviewer: '', reviewedAt: '',
        relatedCaseId: '', personalDataRemoved: false } };
    const blobUrl = URL.createObjectURL(new Blob([JSON.stringify(sample, null, 2)], { type: 'application/json' }));
    const link = document.createElement('a');
    link.href = blobUrl;
    link.download = `saq-review-${Date.now()}.json`;
    link.click();
    setTimeout(() => URL.revokeObjectURL(blobUrl), 1000);
  };

  return (
    <div className="container">
      <PageHeader eyebrow="Проверка объявления" title="Не спешите переводить деньги"
        description="Вставьте ссылку на объявление — Saq загрузит его текст и выполнит проверку правилами и обученной ИИ-моделью." />

      <div className="check-layout">
        <section className="card" aria-labelledby="check-form-title">
          <h2 id="check-form-title" className="visually-hidden">Данные объявления</h2>
          <div className="tabs" role="tablist" aria-label="Способ проверки">
            <button type="button" role="tab" disabled={submitting} aria-selected={mode === 'manual'} className="tab"
              onClick={() => { setMode('manual'); clearResults(); }}>По данным</button>
            <button type="button" role="tab" disabled={submitting} aria-selected={mode === 'url'} className="tab"
              onClick={() => { setMode('url'); clearResults(); }}>По ссылке</button>
          </div>

          <form onSubmit={submit} noValidate>
            <fieldset disabled={submitting} style={{ border: 0, padding: 0, margin: 0, minWidth: 0 }}>
            {mode === 'manual' ? (
              <>
                <div className="example-row">
                  <span className="muted small">Примеры:</span>
                  <button type="button" className="chip" onClick={() => fillExample('scam')}>Подозрительное</button>
                  <button type="button" className="chip" onClick={() => fillExample('ok')}>Обычное</button>
                </div>
                <div className="grid-2">
                  <SelectField label="Категория" name="category" value={form.category} onChange={update(setForm)}
                    options={CATEGORIES} required error={errors.category} />
                  <TextField label="Сегмент для сравнения цены" name="segment" value={form.segment}
                    onChange={update(setForm)} placeholder="1-room, toyota-camry-2018, iphone-15-128" hint="Для сравнения авто с Kolesa: марка-модель-год латиницей, например toyota-camry-2018"
                    error={errors.segment} />
                </div>
                <TextField label="Заголовок" name="title" value={form.title} onChange={update(setForm)}
                  required maxLength={500} error={errors.title} />
                <TextArea label="Текст объявления" name="description" value={form.description}
                  onChange={update(setForm)} rows={4} maxLength={5000} error={errors.description} />
                <div className="grid-2">
                  <TextField label="Цена, ₸" name="price" type="number" min="0" inputMode="numeric"
                    value={form.price} onChange={update(setForm)} required hint="0 — договорная" error={errors.price} />
                  <TextField label="Город" name="city" value={form.city} onChange={update(setForm)}
                    error={errors.city} />
                </div>
                <div className="grid-2">
                  <TextField label="Возраст аккаунта продавца, дней" name="sellerAccountAgeDays" type="number" min="0"
                    value={form.sellerAccountAgeDays} onChange={update(setForm)} error={errors.sellerAccountAgeDays} />
                  <TextField label="Объявлений у продавца" name="sellerActiveListings" type="number" min="0"
                    value={form.sellerActiveListings} onChange={update(setForm)} error={errors.sellerActiveListings} />
                </div>
                <TextField label="Телефон продавца" name="phone" type="tel" value={form.phone}
                  onChange={update(setForm)} placeholder="+7 701 123 45 67"
                  hint="Сохраняется только в виде хеша" error={errors.phone} />
                <TextArea label="Ссылки на фото (через пробел или с новой строки)" name="imageUrls" rows={2}
                  value={form.imageUrls} onChange={update(setForm)} error={errors.imageUrls} />
              </>
            ) : (
              <>
                <TextField label="Ссылка на объявление" name="url" type="url" value={urlForm.url}
                  onChange={update(setUrlForm)} placeholder="https://…" required error={errors.url}
                  hint={import.meta.env.VITE_PUBLIC_DEMO === 'true'
                    ? 'Вставьте HTTPS-ссылку на объявление с Krisha.kz, Kolesa.kz или OLX.kz.'
                    : 'Ссылка на конкретное объявление Krisha.kz, Kolesa.kz, OLX.kz или другую доступную страницу. ИИ анализирует загруженный текст объявления.'} />
                <SelectField label="Категория" name="category" value={urlForm.category}
                  onChange={update(setUrlForm)} options={CATEGORIES} required error={errors.category} />
                <p className="muted small">Если площадка блокирует загрузку или требует вход, скопируйте текст объявления во вкладку «По данным». Проверка текста не подтверждает подлинность сайта или продавца.</p>
              </>
            )}

            <TextArea label="Сообщение собеседника (необязательно)" name="chat" value={chat}
              onChange={event => { setChat(event.target.value); clearResults(); }}
              rows={3} maxLength={5000} placeholder="Вставьте просьбу продавца или покупателя"
              hint="Уберите имена, номера и коды. Сообщение проверяется отдельно и не попадает в историю или файл разметки." />
            {serverError && <Alert type="error" title="Объявление проверить не удалось">{serverError}</Alert>}
            <Button type="submit" loading={submitting} icon="search" className="btn-block">
              {submitting ? (mode === 'url' ? 'Загружаем и проверяем…' : 'Проверяем…')
                : chat.trim() ? 'Проверить объявление и сообщение' : 'Проверить объявление'}
            </Button>
            </fieldset>
          </form>
        </section>

        <section id="result" className="card result-card" tabIndex={-1} aria-live="polite"
          aria-labelledby="result-title">
          <h2 id="result-title">Результат</h2>
          {chatWarning && <Alert type="error" title="Приостановите сделку">
            В переписке есть сигнал риска. Проверьте просьбу собеседника, даже если в объявлении мало признаков риска.
          </Alert>}
          {chatError && <Alert type="error" title="Сообщение проверить не удалось">{chatError}</Alert>}
          <AiAssessment assessment={chatResult} title="Анализ сообщения собеседника" />
          {serverError && chatResult && <p>Доступен только анализ сообщения. Проверьте объявление вручную.</p>}
          {result?.extractedListing && (
            <section aria-label="Данные со страницы">
              <h3>Что удалось извлечь по ссылке</h3>
              <p><strong>{result.extractedListing.title}</strong></p>
              <p>Цена: {Number(result.extractedListing.price) > 0
                ? `${Number(result.extractedListing.price).toLocaleString('ru-RU')} ₸`
                : 'не извлечена или договорная'} · Город: {result.extractedListing.city || 'не извлечён'}</p>
              <p className="muted small" style={{ overflowWrap: 'anywhere' }}>Источник: {result.extractedListing.sourceUrl}</p>
              <details open={result.status === 'INSUFFICIENT_CONTENT'}>
                <summary>Извлечённое описание</summary>
                <p style={{ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' }}>{result.extractedListing.description || 'Описание не извлечено'}</p>
              </details>
              <p className="muted small">Проверьте полноту текста. Возраст аккаунта и данные продавца автоматически не подтверждаются.</p>
              <Button variant="secondary" onClick={editExtracted}>Дополнить данные вручную</Button>
            </section>
          )}
          {!result ? (chatResult || chatError || serverError ? null :
            <div className="state state-empty compact">
              <p>Заполните форму слева и нажмите «Проверить». Здесь появится оценка риска и объяснение.</p>
            </div>
          ) : result.status === 'INSUFFICIENT_CONTENT' ? (
            <Alert type="warning" title="Недостаточно данных для проверки">{result.recommendation}</Alert>
          ) : (
            <>
              <h3>Оценка по правилам</h3>
              {result.level === 'LOW' && (chatWarning || chatUncertain) ? (
                <Alert title="Нужна ручная проверка">
                  Объявление получило {result.score} из 100 по правилам. Проверьте переписку до продолжения сделки.
                </Alert>
              ) : result.level === 'LOW' && result.ai?.model && (result.ai.model.score == null || result.ai.model.score >= 50) ? (
                <Alert title="Нужна ручная проверка">
                  Правила дали {result.score} из 100. {result.ai.model.score == null
                    ? 'Модели не хватило данных для оценки текста.'
                    : 'Модель нашла сходство с подозрительными сообщениями.'} Безопасность сделки не подтверждена.
                </Alert>
              ) : <>
                <RiskMeter score={result.score} level={result.level} />
                <p className={`recommendation level-${result.level}`}>{result.recommendation}</p>
              </>}
              {result.evidence && <section>
                <h3>История контакта и фото</h3>
                <p>{result.evidence.phoneChecked
                  ? `Других заголовков с этим телефоном — ${result.evidence.otherTitles}. Подтверждённых модератором жалоб — ${result.evidence.confirmedReports}.`
                  : 'Телефон не указан. История контакта не проверена.'}</p>
                <p>Ссылок на фото проверено — {result.evidence.urlCount}. По содержимому — {result.evidence.photosCompared}.</p>
                {result.evidence.similarPhoto && <Alert title="Найдено похожее фото">Уточните происхождение снимка. Совпадение само по себе не доказывает обман.</Alert>}
                <p className="muted small">Сравниваем до двух доступных фото с Kolesa, Krisha и OLX с последними 500 проверками с фото в Saq.</p>
              </section>}
              <AiAssessment assessment={result.ai} />
              <h3>Найденные признаки по правилам</h3>
              {result.signals.length === 0 ? (
                <p className="muted">По доступным данным ни одно правило не сработало.</p>
              ) : (
                <ul className="signals">
                  {result.signals.map((s) => (
                    <li key={s.code}>
                      <span className="signal-weight" aria-label={`вес ${s.weight}`}>+{s.weight}</span>
                      <div>
                        <strong>{signalName(s.code)}</strong>
                        <p>{s.reason}</p>
                        {SIGNALS[s.code] && <p className="muted small">{SIGNALS[s.code].desc}</p>}
                      </div>
                    </li>
                  ))}
                </ul>
              )}
              <div className="result-actions">
                {isAuthenticated ? (
                  <Button variant="secondary" icon="flag" onClick={reportFromCheck}>Пожаловаться на объявление</Button>
                ) : (
                  <p className="muted small">
                    <Link to="/login">Войдите</Link>, чтобы сохранять проверки и отправлять жалобы.
                  </p>
                )}
              </div>
            </>
          )}
          {result && checkedListing && <details style={{ marginTop: 16 }}>
            <summary>Сохранить пример для разметки</summary>
            <form onSubmit={saveForReview}>
              <SelectField label="Чем закончилась сделка?" name="reportedOutcome"
                options={{ unknown: 'Пока неизвестно', completed: 'Сделка завершена', incident: 'Столкнулся с обманом' }} />
              <TextField label="Номер жалобы в Saq, если есть" name="reportId" type="number" min="1" />
              <p className="muted small">Файл сохранится на вашем устройстве. В него войдут текст, цена, категория, ссылка и ваш ответ. Перед обучением нужна отдельная проверка.</p>
              <Button type="submit" variant="secondary">Скачать пример JSON</Button>
            </form>
          </details>}
        </section>
      </div>
    </div>
  );
}
