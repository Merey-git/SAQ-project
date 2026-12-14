import { createContext, useCallback, useContext, useMemo, useState } from 'react';
import { configureClient } from '../api/client.js';
import { authApi } from '../api/endpoints.js';
import { TOKEN_STORAGE_KEY } from '../config.js';

const AuthContext = createContext(null);

function readStored() {
  try {
    const raw = localStorage.getItem(TOKEN_STORAGE_KEY);
    if (!raw) return null;
    const session = JSON.parse(raw);
    if (!session?.token || new Date(session.expiresAt) <= new Date()) return null;
    return session;
  } catch {
    return null;
  }
}

/**
 * Состояние входа: токен и пользователь. Токен хранится в localStorage до окончания срока,
 * при ответе 401 (токен отозван или истёк) сессия очищается.
 */
export function AuthProvider({ children }) {
  const [session, setSession] = useState(readStored);

  const save = useCallback((next) => {
    setSession(next);
    try {
      if (next) localStorage.setItem(TOKEN_STORAGE_KEY, JSON.stringify(next));
      else localStorage.removeItem(TOKEN_STORAGE_KEY);
    } catch {
      /* приватный режим браузера — работаем без сохранения */
    }
  }, []);

  // Настраиваем API-клиент сразу при рендере (а не в useEffect): эффекты дочерних страниц
  // выполняются раньше эффектов провайдера, и первые запросы должны уже уходить с токеном.
  configureClient({
    getToken: () => readStored()?.token ?? null,
    onUnauthorized: () => save(null)
  });

  const login = useCallback(async (credentials) => {
    const response = await authApi.login(credentials);
    save({ token: response.token, expiresAt: response.expiresAt, user: response.user });
    return response.user;
  }, [save]);

  const register = useCallback(async (data) => {
    const response = await authApi.register(data);
    save({ token: response.token, expiresAt: response.expiresAt, user: response.user });
    return response.user;
  }, [save]);

  const logout = useCallback(async () => {
    try {
      await authApi.logout();
    } catch {
      /* даже если сервер недоступен, локальную сессию закрываем */
    }
    save(null);
  }, [save]);

  const value = useMemo(() => {
    const user = session?.user ?? null;
    return {
      user,
      isAuthenticated: Boolean(user),
      hasRole: (...roles) => Boolean(user && roles.includes(user.role)),
      login,
      register,
      logout
    };
  }, [session, login, register, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth должен использоваться внутри AuthProvider');
  return context;
}
