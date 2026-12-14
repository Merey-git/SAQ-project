import { API_BASE_URL } from '../config.js';

/** Ошибка API: статус, понятное сообщение и ошибки по полям из ответа сервера. */
export class ApiError extends Error {
  constructor(status, message, fieldErrors = {}, requestId) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
    this.requestId = requestId;
  }
}

let tokenProvider = () => null;
let unauthorizedHandler = () => {};

/** AuthContext сообщает клиенту, откуда брать токен и что делать при 401. */
export function configureClient({ getToken, onUnauthorized }) {
  tokenProvider = getToken;
  unauthorizedHandler = onUnauthorized;
}

const NETWORK_MESSAGE = 'Сервер недоступен. Проверьте подключение и попробуйте ещё раз.';

function toQuery(params) {
  if (!params) return '';
  const search = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') search.append(key, value);
  });
  const text = search.toString();
  return text ? `?${text}` : '';
}

/**
 * Единая точка обращения к backend: базовый адрес, заголовки, токен,
 * разбор JSON и превращение ошибок сервера в ApiError.
 */
export async function request(path, { method = 'GET', body, params, signal } = {}) {
  const headers = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const token = tokenProvider();
  if (token) headers.Authorization = `Bearer ${token}`;

  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}${toQuery(params)}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal
    });
  } catch (error) {
    if (error.name === 'AbortError') throw error;
    throw new ApiError(0, NETWORK_MESSAGE);
  }

  if (response.status === 204) return null;
  const data = await response.json().catch(() => null);

  if (!response.ok) {
    if (response.status === 401 && token) unauthorizedHandler();
    const fieldErrors = {};
    (data?.fieldErrors || []).forEach(({ field, message }) => {
      if (!fieldErrors[field]) fieldErrors[field] = message;
    });
    const message = data?.message || defaultMessage(response.status);
    throw new ApiError(response.status, message, fieldErrors, data?.requestId);
  }
  return data;
}

function defaultMessage(status) {
  if (status === 401) return 'Нужно войти в систему';
  if (status === 403) return 'Недостаточно прав';
  if (status === 404) return 'Не найдено';
  if (status >= 500) return 'Ошибка на сервере. Попробуйте позже.';
  return `Ошибка запроса (${status})`;
}

export const api = {
  get: (path, params, signal) => request(path, { params, signal }),
  post: (path, body) => request(path, { method: 'POST', body }),
  put: (path, body) => request(path, { method: 'PUT', body }),
  patch: (path, body) => request(path, { method: 'PATCH', body }),
  delete: (path) => request(path, { method: 'DELETE' })
};
