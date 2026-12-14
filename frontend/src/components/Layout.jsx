import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { SWAGGER_URL } from '../config.js';
import { RoleBadge } from './Badges.jsx';
import Icon from './Icon.jsx';

function NavItem({ to, icon, children, end }) {
  return (
    <NavLink to={to} end={end} className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}>
      <Icon name={icon} />
      <span>{children}</span>
    </NavLink>
  );
}

/** Каркас страниц: ссылка «к содержимому», шапка с навигацией по ролям, основная часть и подвал. */
export default function Layout() {
  const { user, isAuthenticated, hasRole, logout } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);
  const location = useLocation();
  const navigate = useNavigate();

  useEffect(() => setMenuOpen(false), [location.pathname]);

  const onLogout = async () => {
    await logout();
    navigate('/login', { replace: true, state: { loggedOut: true } });
  };

  return (
    <div className="app">
      <a className="skip-link" href="#main">Перейти к содержимому</a>
      <header className="topbar">
        <div className="topbar-inner">
          <Link to="/" className="brand" aria-label="Saq — на главную">
            <Icon name="shield" size={26} />
            <span>Saq</span>
          </Link>
          <button type="button" className="menu-toggle" aria-expanded={menuOpen} aria-controls="main-nav"
            onClick={() => setMenuOpen((v) => !v)}>
            <Icon name={menuOpen ? 'close' : 'menu'} />
            <span className="visually-hidden">Меню</span>
          </button>
          <nav id="main-nav" className={`main-nav${menuOpen ? ' open' : ''}`} aria-label="Основная навигация">
            <NavItem to="/" icon="search" end>Проверка</NavItem>
            <NavItem to="/messages" icon="search">SMS и переписка</NavItem>
            {isAuthenticated && <NavItem to="/reports" icon="flag">Жалобы</NavItem>}
            {isAuthenticated && <NavItem to="/my-checks" icon="list">Мои проверки</NavItem>}
            <NavItem to="/stats" icon="chart">Статистика</NavItem>
            {hasRole('MODERATOR', 'ADMIN') && <NavItem to="/moderation" icon="gavel">Модерация</NavItem>}
            {hasRole('ADMIN') && <NavItem to="/admin" icon="users">Админ</NavItem>}
            <div className="nav-user">
              {isAuthenticated ? (
                <>
                  <span className="user-chip" title={user.email}>
                    <span className="user-name">{user.fullName}</span>
                    <RoleBadge role={user.role} />
                  </span>
                  <button type="button" className="btn btn-ghost btn-sm" onClick={onLogout}>
                    <Icon name="logout" /> <span>Выйти</span>
                  </button>
                </>
              ) : (
                <>
                  <Link className="btn btn-ghost btn-sm" to="/login">Войти</Link>
                  <Link className="btn btn-primary btn-sm" to="/register">Регистрация</Link>
                </>
              )}
            </div>
          </nav>
        </div>
      </header>
      <main id="main" tabIndex={-1}>
        {import.meta.env.VITE_PUBLIC_DEMO === 'true' && (
          <div className="container">
            <p className="muted small">Открытая демоверсия. Используйте вымышленные данные и отдельный пароль. Не вводите реальные коды и реквизиты.</p>
          </div>
        )}
        <Outlet />
      </main>
      <footer className="footer">
        <div className="container footer-inner">
          <p>Saq — дипломный проект, Narxoz University, 2026. Экспериментальная система проверки.</p>
          <p>
            <a href={SWAGGER_URL} target="_blank" rel="noreferrer">Документация API (Swagger)</a>
          </p>
        </div>
      </footer>
    </div>
  );
}
