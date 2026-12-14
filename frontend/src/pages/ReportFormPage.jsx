import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { reportsApi } from '../api/endpoints.js';
import Button from '../components/Button.jsx';
import { SelectField, TextArea, TextField } from '../components/FormField.jsx';
import PageHeader from '../components/PageHeader.jsx';
import { Alert, ErrorState, LoadingState } from '../components/States.jsx';
import { useToast } from '../components/Toast.jsx';
import { useDocumentTitle } from '../hooks/useDocumentTitle.js';
import { CATEGORIES } from '../utils/dictionaries.js';
import { hasErrors, validateReport } from '../utils/validation.js';

const EMPTY = { title: '', category: '', city: '', price: '', description: '', sourceUrl: '', phone: '' };

/** Создание (/reports/new) и редактирование (/reports/:id/edit) жалобы. */
export default function ReportFormPage() {
  const { id } = useParams();
  const isEdit = Boolean(id);
  useDocumentTitle(isEdit ? 'Редактирование жалобы' : 'Новая жалоба');
  const navigate = useNavigate();
  const location = useLocation();
  const toast = useToast();

  const [form, setForm] = useState(() => ({ ...EMPTY, ...(location.state?.prefill || {}) }));
  const [existing, setExisting] = useState(null);
  const [loadState, setLoadState] = useState({ loading: isEdit, error: null });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [saving, setSaving] = useState(false);

  const load = () => {
    if (!isEdit) return undefined;
    const controller = new AbortController();
    setLoadState({ loading: true, error: null });
    reportsApi.get(id, controller.signal)
      .then((report) => {
        setExisting(report);
        setForm({
          title: report.title, category: report.category, city: report.city,
          price: report.price ?? '', description: report.description, sourceUrl: report.sourceUrl ?? '', phone: ''
        });
        setLoadState({ loading: false, error: null });
      })
      .catch((error) => { if (error.name !== 'AbortError') setLoadState({ loading: false, error }); });
    return () => controller.abort();
  };
  // eslint-disable-next-line react-hooks/exhaustive-deps
  useEffect(load, [id]);

  const onChange = (e) => {
    const { name, value } = e.target;
    setForm((f) => ({ ...f, [name]: value }));
    setErrors((er) => ({ ...er, [name]: undefined }));
  };

  const onSubmit = async (e) => {
    e.preventDefault();
    const clientErrors = validateReport(form);
    setErrors(clientErrors);
    setServerError(null);
    if (hasErrors(clientErrors)) {
      document.querySelector('[aria-invalid="true"]')?.focus();
      return;
    }
    const payload = {
      title: form.title.trim(),
      category: form.category,
      city: form.city.trim(),
      price: form.price === '' ? null : Number(form.price),
      description: form.description.trim(),
      sourceUrl: form.sourceUrl.trim() || null,
      phone: form.phone.trim() || null
    };
    setSaving(true);
    try {
      const saved = isEdit ? await reportsApi.update(id, payload) : await reportsApi.create(payload);
      toast.success(isEdit ? 'Изменения сохранены' : 'Жалоба отправлена на модерацию');
      navigate(`/reports/${saved.id}`, { replace: isEdit });
    } catch (error) {
      setErrors(error.fieldErrors || {});
      setServerError(error.message);
      setSaving(false);
    }
  };

  if (loadState.loading) return <div className="container narrow"><LoadingState /></div>;
  if (loadState.error) return <div className="container narrow"><ErrorState error={loadState.error} onRetry={load} /></div>;

  const locked = isEdit && existing && !existing.canEdit;

  return (
    <div className="container narrow">
      <Link to={isEdit ? `/reports/${id}` : '/reports'} className="back-link">← Назад</Link>
      <PageHeader title={isEdit ? 'Редактирование жалобы' : 'Новая жалоба'}
        description="Опишите объявление и что вызвало подозрение. Модератор проверит жалобу." />
      {locked && (
        <Alert type="info" title="Изменить нельзя">Жалоба уже рассмотрена модератором или принадлежит другому пользователю.</Alert>
      )}
      <form className="card" onSubmit={onSubmit} noValidate>
        <fieldset disabled={locked || saving}>
          <legend className="visually-hidden">Данные жалобы</legend>
          <TextField label="Заголовок объявления" name="title" value={form.title} onChange={onChange}
            required maxLength={150} error={errors.title} />
          <div className="grid-2">
            <SelectField label="Категория" name="category" value={form.category} onChange={onChange}
              options={CATEGORIES} placeholder="Выберите…" required error={errors.category} />
            <TextField label="Город" name="city" value={form.city} onChange={onChange} required maxLength={60}
              error={errors.city} />
          </div>
          <div className="grid-2">
            <TextField label="Цена, ₸" name="price" type="number" min="0" value={form.price} onChange={onChange}
              hint="Необязательно" error={errors.price} />
            <TextField label="Телефон продавца" name="phone" type="tel" value={form.phone} onChange={onChange}
              placeholder="+7 701 123 45 67" error={errors.phone}
              hint={isEdit && existing?.phoneMasked
                ? `Сейчас: ${existing.phoneMasked}. Оставьте пустым, чтобы не менять`
                : 'Хранится только в виде хеша и маски'} />
          </div>
          <TextField label="Ссылка на объявление" name="sourceUrl" type="url" value={form.sourceUrl}
            onChange={onChange} placeholder="https://…" maxLength={500} error={errors.sourceUrl} />
          <TextArea label="Что произошло" name="description" value={form.description} onChange={onChange}
            rows={5} required maxLength={2000} error={errors.description}
            hint={`${form.description.length} / 2000`} />
        </fieldset>
        {serverError && <Alert type="error" title="Не удалось сохранить">{serverError}</Alert>}
        <div className="form-actions">
          <Link className="btn btn-secondary" to={isEdit ? `/reports/${id}` : '/reports'}>Отмена</Link>
          <Button type="submit" loading={saving} disabled={locked}>{isEdit ? 'Сохранить' : 'Отправить жалобу'}</Button>
        </div>
      </form>
    </div>
  );
}
