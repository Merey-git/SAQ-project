import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import Button from '../components/Button.jsx';
import { TextField } from '../components/FormField.jsx';
import { Alert } from '../components/States.jsx';
import { useToast } from '../components/Toast.jsx';
import { useDocumentTitle } from '../hooks/useDocumentTitle.js';
import { hasErrors, validateRegister } from '../utils/validation.js';

export default function RegisterPage() {
  useDocumentTitle('Регистрация');
  const { register } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const [form, setForm] = useState({ fullName: '', email: '', password: '', confirmPassword: '' });
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState(null);
  const [loading, setLoading] = useState(false);

  const onChange = (e) => {
    setForm((f) => ({ ...f, [e.target.name]: e.target.value }));
    setErrors((er) => ({ ...er, [e.target.name]: undefined }));
  };

  const onSubmit = async (e) => {
    e.preventDefault();
    const clientErrors = validateRegister(form);
    setErrors(clientErrors);
    setServerError(null);
    if (hasErrors(clientErrors)) return;
    setLoading(true);
    try {
      await register({ fullName: form.fullName.trim(), email: form.email.trim(), password: form.password });
      toast.success('Аккаунт создан. Добро пожаловать!');
      navigate('/reports', { replace: true });
    } catch (error) {
      setErrors(error.fieldErrors || {});
      setServerError(error.message);
      setLoading(false);
    }
  };

  return (
    <div className="container narrow auth-page">
      <section className="card">
        <h1>Регистрация</h1>
        <form onSubmit={onSubmit} noValidate>
          <TextField label="Имя" name="fullName" autoComplete="name" value={form.fullName} onChange={onChange}
            required maxLength={80} error={errors.fullName} />
          <TextField label="Email" name="email" type="email" autoComplete="email" value={form.email}
            onChange={onChange} required error={errors.email} />
          <TextField label="Пароль" name="password" type="password" autoComplete="new-password"
            value={form.password} onChange={onChange} required hint="От 8 символов, буквы и цифры"
            error={errors.password} />
          <TextField label="Повторите пароль" name="confirmPassword" type="password" autoComplete="new-password"
            value={form.confirmPassword} onChange={onChange} required error={errors.confirmPassword} />
          {serverError && <Alert type="error">{serverError}</Alert>}
          <Button type="submit" loading={loading} className="btn-block">Создать аккаунт</Button>
        </form>
        <p className="muted">Уже есть аккаунт? <Link to="/login">Войдите</Link></p>
      </section>
    </div>
  );
}
