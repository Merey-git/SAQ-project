import { Link, Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import PageHeader from './PageHeader.jsx';

/**
 * Закрывает страницу от гостей (переход на вход с возвратом обратно)
 * и от пользователей без нужной роли (сообщение 403).
 * Это только удобство интерфейса: настоящую проверку прав делает backend.
 */
export default function ProtectedRoute({ roles, children }) {
  const { isAuthenticated, hasRole } = useAuth();
  const location = useLocation();

  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  }
  if (roles && !hasRole(...roles)) {
    return (
      <section className="container narrow">
        <PageHeader title="Доступ запрещён" description="Для этого раздела нужна другая роль." />
        <Link className="btn btn-secondary" to="/">На главную</Link>
      </section>
    );
  }
  return children;
}
