import { NavLink, Outlet } from 'react-router-dom';
import PageHeader from '../../components/PageHeader.jsx';

/** Общий каркас административного раздела с вкладками. */
export default function AdminLayout() {
  const tab = ({ isActive }) => `tab${isActive ? ' active' : ''}`;
  return (
    <div className="container">
      <PageHeader eyebrow="Администрирование" title="Управление системой"
        description="Пользователи и роли, словарь фраз текстовых правил и рыночные цены." />
      <nav className="tabs" aria-label="Разделы администрирования">
        <NavLink to="/admin" end className={tab}>Обзор</NavLink>
        <NavLink to="/admin/users" className={tab}>Пользователи</NavLink>
        <NavLink to="/admin/phrases" className={tab}>Словарь фраз</NavLink>
        <NavLink to="/admin/prices" className={tab}>Рыночные цены</NavLink>
      </nav>
      <Outlet />
    </div>
  );
}
