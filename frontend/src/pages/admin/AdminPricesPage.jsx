import { useState } from 'react';
import { adminApi } from '../../api/endpoints.js';
import Button from '../../components/Button.jsx';
import ConfirmDialog from '../../components/ConfirmDialog.jsx';
import { SelectField, TextField } from '../../components/FormField.jsx';
import Pagination from '../../components/Pagination.jsx';
import { Alert, EmptyState, ErrorState, LoadingState } from '../../components/States.jsx';
import { useToast } from '../../components/Toast.jsx';
import { useAsync } from '../../hooks/useAsync.js';
import { useDocumentTitle } from '../../hooks/useDocumentTitle.js';
import { CATEGORIES } from '../../utils/dictionaries.js';
import { dateTime, money } from '../../utils/format.js';
import { hasErrors, validateMarketPrice } from '../../utils/validation.js';

const EMPTY = { category: '', city: '*', segment: '', medianPrice: '' };

/** Медианные рыночные цены для правила «Цена ниже рынка». */
export default function AdminPricesPage() {
  useDocumentTitle('Рыночные цены');
  const toast = useToast();
  const [category, setCategory] = useState('');
  const [page, setPage] = useState(0);
  const [form, setForm] = useState(EMPTY);
  const [editingId, setEditingId] = useState(null);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [saving, setSaving] = useState(false);
  const [toDelete, setToDelete] = useState(null);
  const [deleting, setDeleting] = useState(false);

  const { data, loading, error, reload } = useAsync(
    (signal) => adminApi.prices({ category, page, size: 20 }, signal), [category, page]);

  const onChange = (e) => {
    setForm((f) => ({ ...f, [e.target.name]: e.target.value }));
    setErrors((er) => ({ ...er, [e.target.name]: undefined }));
  };
  const reset = () => { setForm(EMPTY); setEditingId(null); setErrors({}); setServerError(null); };

  const onSubmit = async (e) => {
    e.preventDefault();
    const clientErrors = validateMarketPrice(form);
    setErrors(clientErrors);
    setServerError(null);
    if (hasErrors(clientErrors)) return;
    setSaving(true);
    try {
      const payload = { category: form.category, city: form.city.trim(), segment: form.segment.trim(),
        medianPrice: Number(form.medianPrice) };
      if (editingId) await adminApi.updatePrice(editingId, payload);
      else await adminApi.createPrice(payload);
      toast.success(editingId ? 'Цена обновлена' : 'Цена добавлена');
      reset();
      reload();
    } catch (err) {
      setErrors(err.fieldErrors || {});
      setServerError(err.message);
    } finally {
      setSaving(false);
    }
  };

  const startEdit = (p) => {
    setEditingId(p.id);
    setForm({ category: p.category, city: p.city, segment: p.segment, medianPrice: String(p.medianPrice) });
    setErrors({});
    setServerError(null);
  };

  const confirmDelete = async () => {
    setDeleting(true);
    try {
      await adminApi.deletePrice(toDelete.id);
      toast.success('Цена удалена');
      setToDelete(null);
      reload();
    } catch (err) {
      toast.error(err.message);
    } finally {
      setDeleting(false);
    }
  };

  return (
    <>
      <form className="card" onSubmit={onSubmit} noValidate>
        <h2>{editingId ? 'Изменить цену' : 'Добавить цену'}</h2>
        <div className="grid-4">
          <SelectField label="Категория" name="category" value={form.category} onChange={onChange}
            options={CATEGORIES} placeholder="Выберите…" required error={errors.category} />
          <TextField label="Город" name="city" value={form.city} onChange={onChange} required
            hint="* — любой город" error={errors.city} />
          <TextField label="Сегмент" name="segment" value={form.segment} onChange={onChange} required
            placeholder="1-room" error={errors.segment} />
          <TextField label="Медиана, ₸" name="medianPrice" type="number" min="1" value={form.medianPrice}
            onChange={onChange} required error={errors.medianPrice} />
        </div>
        {serverError && <Alert type="error">{serverError}</Alert>}
        <div className="form-actions">
          {editingId && <button type="button" className="btn btn-secondary" onClick={reset}>Отмена</button>}
          <Button type="submit" loading={saving} icon={editingId ? 'check' : 'plus'}>
            {editingId ? 'Сохранить' : 'Добавить'}
          </Button>
        </div>
      </form>

      <div className="filters card">
        <div className="field">
          <label htmlFor="price-category">Категория</label>
          <select id="price-category" value={category} onChange={(e) => { setCategory(e.target.value); setPage(0); }}>
            <option value="">Все</option>
            {Object.entries(CATEGORIES).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </div>
      </div>

      {loading && !data && <LoadingState />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && !error && (data.content.length === 0 ? <EmptyState title="Цен пока нет" /> : (
        <>
          <table className="table">
            <caption className="visually-hidden">Рыночные цены</caption>
            <thead>
              <tr>
                <th scope="col">Категория</th>
                <th scope="col">Город</th>
                <th scope="col">Сегмент</th>
                <th scope="col">Медиана</th>
                <th scope="col">Обновлено</th>
                <th scope="col"><span className="visually-hidden">Действия</span></th>
              </tr>
            </thead>
            <tbody>
              {data.content.map((p) => (
                <tr key={p.id}>
                  <td data-label="Категория">{CATEGORIES[p.category]}</td>
                  <td data-label="Город">{p.city === '*' ? 'Любой' : p.city}</td>
                  <td data-label="Сегмент"><code>{p.segment}</code></td>
                  <td data-label="Медиана">{money(p.medianPrice)}</td>
                  <td data-label="Обновлено">{dateTime(p.updatedAt)}</td>
                  <td className="row-actions">
                    <button type="button" className="btn btn-secondary btn-sm" onClick={() => startEdit(p)}
                      aria-label={`Изменить цену ${p.segment}`}>Изменить</button>
                    <button type="button" className="btn btn-danger btn-sm" onClick={() => setToDelete(p)}
                      aria-label={`Удалить цену ${p.segment}`}>Удалить</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements}
            onChange={setPage} />
        </>
      ))}

      <ConfirmDialog open={Boolean(toDelete)} title="Удалить цену?" danger confirmText="Удалить"
        loading={deleting} onConfirm={confirmDelete} onCancel={() => setToDelete(null)}>
        <p>Для сегмента «{toDelete?.segment}» правило «Цена ниже рынка» перестанет срабатывать.</p>
      </ConfirmDialog>
    </>
  );
}
