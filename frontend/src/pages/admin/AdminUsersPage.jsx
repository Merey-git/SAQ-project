import { useEffect, useState } from 'react';
import { adminApi } from '../../api/endpoints.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { RoleBadge } from '../../components/Badges.jsx';
import ConfirmDialog from '../../components/ConfirmDialog.jsx';
import Pagination from '../../components/Pagination.jsx';
import { EmptyState, ErrorState, LoadingState } from '../../components/States.jsx';
import { useToast } from '../../components/Toast.jsx';
import { DEFAULT_PAGE_SIZE } from '../../config.js';
import { useAsync } from '../../hooks/useAsync.js';
import { useDocumentTitle } from '../../hooks/useDocumentTitle.js';
import { ROLES } from '../../utils/dictionaries.js';
import { dateTime } from '../../utils/format.js';

export default function AdminUsersPage() {
  useDocumentTitle('Пользователи');
  const { user: me } = useAuth();
  const toast = useToast();
  const [search, setSearch] = useState('');
  const [q, setQ] = useState('');
  const [role, setRole] = useState('');
  const [page, setPage] = useState(0);
  const [busyId, setBusyId] = useState(null);
  const [toDelete, setToDelete] = useState(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    const t = setTimeout(() => { setQ(search); setPage(0); }, 400);
    return () => clearTimeout(t);
  }, [search]);

  const { data, loading, error, reload } = useAsync(
    (signal) => adminApi.users({ q, role, page, size: DEFAULT_PAGE_SIZE, sort: 'createdAt,asc' }, signal),
    [q, role, page]);

  const update = async (u, changes, message) => {
    setBusyId(u.id);
    try {
      await adminApi.updateUser(u.id, changes);
      toast.success(message);
      reload();
    } catch (e) {
      toast.error(e.message);
    } finally {
      setBusyId(null);
    }
  };

  const confirmDelete = async () => {
    setDeleting(true);
    try {
      await adminApi.deleteUser(toDelete.id);
      toast.success(`Пользователь ${toDelete.email} удалён`);
      setToDelete(null);
      reload();
    } catch (e) {
      toast.error(e.message);
    } finally {
      setDeleting(false);
    }
  };

  return (
    <>
      <div className="filters card" role="search">
        <div className="field grow">
          <label htmlFor="user-search">Поиск</label>
          <input id="user-search" type="search" placeholder="Email или имя" value={search}
            onChange={(e) => setSearch(e.target.value)} />
        </div>
        <div className="field">
          <label htmlFor="user-role">Роль</label>
          <select id="user-role" value={role} onChange={(e) => { setRole(e.target.value); setPage(0); }}>
            <option value="">Все</option>
            {Object.entries(ROLES).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </div>
      </div>

      {loading && !data && <LoadingState />}
      {error && <ErrorState error={error} onRetry={reload} />}
      {data && !error && (data.content.length === 0 ? <EmptyState title="Пользователи не найдены" /> : (
        <>
          <table className="table">
            <caption className="visually-hidden">Пользователи</caption>
            <thead>
              <tr>
                <th scope="col">Пользователь</th>
                <th scope="col">Роль</th>
                <th scope="col">Статус</th>
                <th scope="col">Регистрация</th>
                <th scope="col"><span className="visually-hidden">Действия</span></th>
              </tr>
            </thead>
            <tbody>
              {data.content.map((u) => {
                const self = u.id === me.id;
                return (
                  <tr key={u.id}>
                    <td data-label="Пользователь">
                      <span className="row-title">{u.fullName}{self && ' (вы)'}</span>
                      <span className="muted small">{u.email}</span>
                    </td>
                    <td data-label="Роль">
                      {self ? <RoleBadge role={u.role} /> : (
                        <select aria-label={`Роль пользователя ${u.email}`} value={u.role} disabled={busyId === u.id}
                          onChange={(e) => update(u, { role: e.target.value }, `Роль ${u.email} изменена`)}>
                          {Object.entries(ROLES).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
                        </select>
                      )}
                    </td>
                    <td data-label="Статус">
                      <span className={`badge ${u.enabled ? 'level-LOW' : 'level-HIGH'}`}>
                        {u.enabled ? 'Активен' : 'Заблокирован'}
                      </span>
                    </td>
                    <td data-label="Регистрация">{dateTime(u.createdAt)}</td>
                    <td className="row-actions">
                      {!self && (
                        <>
                          <button type="button" className="btn btn-secondary btn-sm" disabled={busyId === u.id}
                            onClick={() => update(u, { enabled: !u.enabled },
                              u.enabled ? `${u.email} заблокирован` : `${u.email} разблокирован`)}>
                            {u.enabled ? 'Заблокировать' : 'Разблокировать'}
                          </button>
                          <button type="button" className="btn btn-danger btn-sm" onClick={() => setToDelete(u)}>
                            Удалить
                          </button>
                        </>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
          <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements}
            onChange={setPage} />
        </>
      ))}

      <ConfirmDialog open={Boolean(toDelete)} title="Удалить пользователя?" danger confirmText="Удалить"
        loading={deleting} onConfirm={confirmDelete} onCancel={() => setToDelete(null)}>
        <p>{toDelete?.email} и все его жалобы будут удалены. Проверки останутся без автора.</p>
      </ConfirmDialog>
    </>
  );
}
