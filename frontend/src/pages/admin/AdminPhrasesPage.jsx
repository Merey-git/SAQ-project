import { useEffect, useState } from 'react';
import { adminApi } from '../../api/endpoints.js';
import Button from '../../components/Button.jsx';
import ConfirmDialog from '../../components/ConfirmDialog.jsx';
import { SelectField, TextField } from '../../components/FormField.jsx';
import Pagination from '../../components/Pagination.jsx';
import { Alert, EmptyState, ErrorState, LoadingState } from '../../components/States.jsx';
import { useToast } from '../../components/Toast.jsx';
import { useAsync } from '../../hooks/useAsync.js';
import { useDocumentTitle } from '../../hooks/useDocumentTitle.js';
import { LANGUAGES, signalName } from '../../utils/dictionaries.js';
import { hasErrors, validatePhrase } from '../../utils/validation.js';

const EMPTY = { ruleCode: '', phrase: '', language: 'ru', active: true };

/** Словарь фраз текстовых правил: изменения сразу влияют на проверку объявлений. */
export default function AdminPhrasesPage() {
  useDocumentTitle('Словарь фраз');
  const toast = useToast();
  const [ruleFilter, setRuleFilter] = useState('');
  const [search, setSearch] = useState('');
  const [q, setQ] = useState('');
  const [page, setPage] = useState(0);
  const [form, setForm] = useState(EMPTY);
  const [editingId, setEditingId] = useState(null);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [saving, setSaving] = useState(false);
  const [toDelete, setToDelete] = useState(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    const t = setTimeout(() => { setQ(search); setPage(0); }, 400);
    return () => clearTimeout(t);
  }, [search]);

  const rules = useAsync((signal) => adminApi.ruleCodes(signal), []);
  const { data, loading, error, reload } = useAsync(
    (signal) => adminApi.phrases({ ruleCode: ruleFilter, q, page, size: 20 }, signal), [ruleFilter, q, page]);

  const ruleOptions = Object.fromEntries((rules.data || []).map((code) => [code, signalName(code)]));

  const onChange = (e) => {
    const { name, value, type, checked } = e.target;
    setForm((f) => ({ ...f, [name]: type === 'checkbox' ? checked : value }));
    setErrors((er) => ({ ...er, [name]: undefined }));
  };

  const reset = () => { setForm(EMPTY); setEditingId(null); setErrors({}); setServerError(null); };

  const onSubmit = async (e) => {
    e.preventDefault();
    const clientErrors = validatePhrase(form);
    setErrors(clientErrors);
    setServerError(null);
    if (hasErrors(clientErrors)) return;
    setSaving(true);
    try {
      const payload = { ...form, phrase: form.phrase.trim() };
      if (editingId) await adminApi.updatePhrase(editingId, payload);
      else await adminApi.createPhrase(payload);
      toast.success(editingId ? 'Фраза обновлена' : 'Фраза добавлена');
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
    setForm({ ruleCode: p.ruleCode, phrase: p.phrase, language: p.language, active: p.active });
    setErrors({});
    setServerError(null);
    document.getElementById('phrase-form')?.scrollIntoView({ behavior: 'smooth' });
  };

  const confirmDelete = async () => {
    setDeleting(true);
    try {
      await adminApi.deletePhrase(toDelete.id);
      toast.success('Фраза удалена');
      setToDelete(null);
      if (editingId === toDelete.id) reset();
      reload();
    } catch (err) {
      toast.error(err.message);
    } finally {
      setDeleting(false);
    }
  };

  return (
    <>
      <form id="phrase-form" className="card" onSubmit={onSubmit} noValidate>
        <h2>{editingId ? 'Изменить фразу' : 'Добавить фразу'}</h2>
        <div className="grid-3">
          <SelectField label="Правило" name="ruleCode" value={form.ruleCode} onChange={onChange}
            options={ruleOptions} placeholder="Выберите…" required error={errors.ruleCode} />
          <TextField label="Фраза" name="phrase" value={form.phrase} onChange={onChange} required maxLength={100}
            hint="Ищется как часть текста, без учёта регистра" error={errors.phrase} />
          <SelectField label="Язык" name="language" value={form.language} onChange={onChange}
            options={LANGUAGES} required error={errors.language} />
        </div>
        <label className="checkbox">
          <input type="checkbox" name="active" checked={form.active} onChange={onChange} />
          <span>Активна (используется при проверке)</span>
        </label>
        {serverError && <Alert type="error">{serverError}</Alert>}
        <div className="form-actions">
          {editingId && <button type="button" className="btn btn-secondary" onClick={reset}>Отмена</button>}
          <Button type="submit" loading={saving} icon={editingId ? 'check' : 'plus'}>
            {editingId ? 'Сохранить' : 'Добавить'}
          </Button>
        </div>
      </form>

      <div className="filters card" role="search">
        <div className="field">
          <label htmlFor="phrase-rule">Правило</label>
          <select id="phrase-rule" value={ruleFilter} onChange={(e) => { setRuleFilter(e.target.value); setPage(0); }}>
            <option value="">Все</option>
            {Object.entries(ruleOptions).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </div>
        <div className="field grow">
          <label htmlFor="phrase-search">Поиск фразы</label>
          <input id="phrase-search" type="search" value={search} onChange={(e) => setSearch(e.target.value)} />
        </div>
      </div>

      {loading && !data && <LoadingState />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && !error && (data.content.length === 0 ? <EmptyState title="Фразы не найдены" /> : (
        <>
          <table className="table">
            <caption className="visually-hidden">Словарь фраз</caption>
            <thead>
              <tr>
                <th scope="col">Фраза</th>
                <th scope="col">Правило</th>
                <th scope="col">Язык</th>
                <th scope="col">Статус</th>
                <th scope="col"><span className="visually-hidden">Действия</span></th>
              </tr>
            </thead>
            <tbody>
              {data.content.map((p) => (
                <tr key={p.id}>
                  <td data-label="Фраза"><code>{p.phrase}</code></td>
                  <td data-label="Правило">{signalName(p.ruleCode)}</td>
                  <td data-label="Язык">{LANGUAGES[p.language]}</td>
                  <td data-label="Статус">{p.active ? 'активна' : <span className="muted">выключена</span>}</td>
                  <td className="row-actions">
                    <button type="button" className="btn btn-secondary btn-sm" onClick={() => startEdit(p)}
                      aria-label={`Изменить фразу ${p.phrase}`}>Изменить</button>
                    <button type="button" className="btn btn-danger btn-sm" onClick={() => setToDelete(p)}
                      aria-label={`Удалить фразу ${p.phrase}`}>Удалить</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements}
            onChange={setPage} />
        </>
      ))}

      <ConfirmDialog open={Boolean(toDelete)} title="Удалить фразу?" danger confirmText="Удалить"
        loading={deleting} onConfirm={confirmDelete} onCancel={() => setToDelete(null)}>
        <p>Фраза «{toDelete?.phrase}» перестанет учитываться при проверке объявлений.</p>
      </ConfirmDialog>
    </>
  );
}
