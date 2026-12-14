// Все настройки фронтенда в одном месте. Адрес API задаётся переменной окружения VITE_API_URL.
export const API_BASE_URL = import.meta.env.VITE_API_URL || '/api/v1';
export const SWAGGER_URL = '/swagger-ui.html';
export const TOKEN_STORAGE_KEY = 'saq.auth';
export const DEFAULT_PAGE_SIZE = 10;
