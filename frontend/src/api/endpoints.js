import { api } from './client.js';

// Все адреса API собраны здесь — страницы не собирают URL сами.

export const authApi = {
  login: (credentials) => api.post('/auth/login', credentials),
  register: (data) => api.post('/auth/register', data),
  logout: () => api.post('/auth/logout'),
  me: () => api.get('/auth/me')
};

export const checksApi = {
  check: (listing) => api.post('/checks', listing),
  checkByUrl: (data) => api.post('/checks/by-url', data),
  my: (params, signal) => api.get('/checks/my', params, signal),
  all: (params, signal) => api.get('/checks', params, signal),
  stats: (signal) => api.get('/stats', undefined, signal),
  evaluation: (signal) => api.get('/evaluation', undefined, signal)
};

export const messagesApi = {
  check: (text) => api.post('/messages/check', { text }),
  model: (signal) => api.get('/messages/model', undefined, signal)
};

export const reportsApi = {
  list: (params, signal) => api.get('/reports', params, signal),
  get: (id, signal) => api.get(`/reports/${id}`, undefined, signal),
  create: (data) => api.post('/reports', data),
  update: (id, data) => api.put(`/reports/${id}`, data),
  remove: (id) => api.delete(`/reports/${id}`),
  moderate: (id, data) => api.patch(`/moderation/reports/${id}`, data)
};

export const adminApi = {
  summary: (signal) => api.get('/admin/summary', undefined, signal),
  users: (params, signal) => api.get('/admin/users', params, signal),
  updateUser: (id, data) => api.patch(`/admin/users/${id}`, data),
  deleteUser: (id) => api.delete(`/admin/users/${id}`),
  ruleCodes: (signal) => api.get('/admin/phrases/rules', undefined, signal),
  phrases: (params, signal) => api.get('/admin/phrases', params, signal),
  createPhrase: (data) => api.post('/admin/phrases', data),
  updatePhrase: (id, data) => api.put(`/admin/phrases/${id}`, data),
  deletePhrase: (id) => api.delete(`/admin/phrases/${id}`),
  prices: (params, signal) => api.get('/admin/market-prices', params, signal),
  createPrice: (data) => api.post('/admin/market-prices', data),
  updatePrice: (id, data) => api.put(`/admin/market-prices/${id}`, data),
  deletePrice: (id) => api.delete(`/admin/market-prices/${id}`)
};
