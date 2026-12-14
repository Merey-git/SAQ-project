import { Route, Routes } from 'react-router-dom';
import Layout from './components/Layout.jsx';
import ProtectedRoute from './components/ProtectedRoute.jsx';
import CheckPage from './pages/CheckPage.jsx';
import MessageCheckPage from './pages/MessageCheckPage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import ModerationPage from './pages/ModerationPage.jsx';
import MyChecksPage from './pages/MyChecksPage.jsx';
import NotFoundPage from './pages/NotFoundPage.jsx';
import RegisterPage from './pages/RegisterPage.jsx';
import ReportDetailsPage from './pages/ReportDetailsPage.jsx';
import ReportFormPage from './pages/ReportFormPage.jsx';
import ReportsPage from './pages/ReportsPage.jsx';
import RulesPage from './pages/RulesPage.jsx';
import StatsPage from './pages/StatsPage.jsx';
import AdminDashboard from './pages/admin/AdminDashboard.jsx';
import AdminLayout from './pages/admin/AdminLayout.jsx';
import AdminPhrasesPage from './pages/admin/AdminPhrasesPage.jsx';
import AdminPricesPage from './pages/admin/AdminPricesPage.jsx';
import AdminUsersPage from './pages/admin/AdminUsersPage.jsx';

const authed = (element, roles) => <ProtectedRoute roles={roles}>{element}</ProtectedRoute>;

/** Маршруты приложения. Публичные: проверка, вход, регистрация, статистика, описание правил. */
export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<CheckPage />} />
        <Route path="messages" element={<MessageCheckPage />} />
        <Route path="login" element={<LoginPage />} />
        <Route path="register" element={<RegisterPage />} />
        <Route path="stats" element={<StatsPage />} />
        <Route path="rules" element={<RulesPage />} />

        <Route path="reports" element={authed(<ReportsPage />)} />
        <Route path="reports/new" element={authed(<ReportFormPage />)} />
        <Route path="reports/:id" element={authed(<ReportDetailsPage />)} />
        <Route path="reports/:id/edit" element={authed(<ReportFormPage />)} />
        <Route path="my-checks" element={authed(<MyChecksPage />)} />

        <Route path="moderation" element={authed(<ModerationPage />, ['MODERATOR', 'ADMIN'])} />

        <Route path="admin" element={authed(<AdminLayout />, ['ADMIN'])}>
          <Route index element={<AdminDashboard />} />
          <Route path="users" element={<AdminUsersPage />} />
          <Route path="phrases" element={<AdminPhrasesPage />} />
          <Route path="prices" element={<AdminPricesPage />} />
        </Route>

        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}
