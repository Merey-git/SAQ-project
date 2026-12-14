import { render } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import App from '../App.jsx';
import { AuthProvider } from '../auth/AuthContext.jsx';
import { ToastProvider } from '../components/Toast.jsx';
import { TOKEN_STORAGE_KEY } from '../config.js';

/** Рендер всего приложения на нужном адресе, при необходимости — с вошедшим пользователем. */
export function renderApp(path = '/', { user } = {}) {
  if (user) {
    localStorage.setItem(TOKEN_STORAGE_KEY, JSON.stringify({
      token: 'test-token',
      expiresAt: new Date(Date.now() + 3600_000).toISOString(),
      user
    }));
  }
  return render(
    <MemoryRouter initialEntries={[path]} future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
      <AuthProvider>
        <ToastProvider>
          <App />
        </ToastProvider>
      </AuthProvider>
    </MemoryRouter>
  );
}

export const USER = { id: 3, email: 'user@saq.kz', fullName: 'Пользователь Ержан', role: 'USER' };
export const ADMIN = { id: 1, email: 'admin@saq.kz', fullName: 'Администратор Saq', role: 'ADMIN' };

export function jsonResponse(body, status = 200) {
  return Promise.resolve({ ok: status < 300, status, json: () => Promise.resolve(body) });
}
