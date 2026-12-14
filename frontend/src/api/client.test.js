import { describe, expect, it, vi } from 'vitest';
import { ApiError, configureClient, request } from './client.js';

function mockFetch(status, body) {
  return vi.spyOn(globalThis, 'fetch').mockResolvedValue({
    ok: status >= 200 && status < 300,
    status,
    json: () => Promise.resolve(body)
  });
}

describe('API-клиент', () => {
  it('добавляет базовый адрес, параметры и токен', async () => {
    configureClient({ getToken: () => 'abc', onUnauthorized: () => {} });
    const fetchMock = mockFetch(200, { ok: true });

    await request('/reports', { params: { q: 'квартира', status: '', page: 0 } });

    const [url, options] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/v1/reports?q=%D0%BA%D0%B2%D0%B0%D1%80%D1%82%D0%B8%D1%80%D0%B0&page=0');
    expect(options.headers.Authorization).toBe('Bearer abc');
  });

  it('превращает ошибку сервера в ApiError с ошибками полей', async () => {
    configureClient({ getToken: () => null, onUnauthorized: () => {} });
    mockFetch(400, { status: 400, message: 'Проверьте поля', fieldErrors: [{ field: 'title', message: 'Слишком коротко' }] });

    const error = await request('/reports', { method: 'POST', body: {} }).catch((e) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(400);
    expect(error.message).toBe('Проверьте поля');
    expect(error.fieldErrors).toEqual({ title: 'Слишком коротко' });
  });

  it('при 401 с токеном вызывает выход', async () => {
    const onUnauthorized = vi.fn();
    configureClient({ getToken: () => 'expired', onUnauthorized });
    mockFetch(401, { status: 401, message: 'Требуется вход' });

    await expect(request('/auth/me')).rejects.toThrow('Требуется вход');
    expect(onUnauthorized).toHaveBeenCalled();
  });

  it('сообщает о недоступном сервере', async () => {
    configureClient({ getToken: () => null, onUnauthorized: () => {} });
    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'));

    await expect(request('/stats')).rejects.toMatchObject({ status: 0, message: expect.stringMatching(/недоступен/) });
  });

  it('возвращает null на 204', async () => {
    configureClient({ getToken: () => 't', onUnauthorized: () => {} });
    mockFetch(204, null);
    await expect(request('/reports/1', { method: 'DELETE' })).resolves.toBeNull();
  });
});
