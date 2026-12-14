import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import Button from '../components/Button.jsx';
import { TextField } from '../components/FormField.jsx';
import { Alert } from '../components/States.jsx';
import { useDocumentTitle } from '../hooks/useDocumentTitle.js';
import { hasErrors, validateLogin } from '../utils/validation.js';

export default function LoginPage() {
  useDocumentTitle('Вход');
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ email: '', password: '' });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [loading, setLoading] = useState(false);

  const onChange = (e) => {
    setForm((f) => ({ ...f, [e.target.name]: e.target.value }));
    setErrors((er) => ({ ...er, [e.target.name]: undefined }));
  };

  const onSubmit = async (e) => {
    e.preventDefault();
    const clientErrors = validateLogin(form);
    setErrors(clientErrors);
    setServerError(null);
    if (hasErrors(clientErrors)) return;
    setLoading(true);
    try {
      await login({ email: form.email.trim(), password: form.password });
      navigate(location.state?.from || '/reports', { replace: true });
    } catch (error) {
      setErrors(error.fieldErrors || {});
      setServerError(error.message);
      setLoading(false);
    }
  };

  return (
    <div className="container narrow auth-page">
      <section className="card">
        <h1>Вход</h1>
        {location.state?.loggedOut && <Alert type="success">Вы вышли из системы.</Alert>}
        {location.state?.from && !location.state?.loggedOut && (
          <Alert type="info">Войдите, чтобы открыть эту страницу.</Alert>
        )}
        <form onSubmit={onSubmit} noValidate>
          <TextField label="Email" name="email" type="email" autoComplete="email" value={form.email}
            onChange={onChange} required error={errors.email} />
          <TextField label="Пароль" name="password" type="password" autoComplete="current-password"
            value={form.password} onChange={onChange} required error={errors.password} />
          {serverError && <Alert type="error">{serverError}</Alert>}
          <Button type="submit" loading={loading} className="btn-block">Войти</Button>
        </form>
        <p className="muted">Нет аккаунта? <Link to="/register">Зарегистрируйтесь</Link></p>
      </section>
    </div>
  );
}
