import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { vi } from 'vitest';
import CheckPage from './CheckPage.jsx';
import { checksApi, messagesApi } from '../api/endpoints.js';

vi.mock('../api/endpoints.js', () => ({ checksApi: { checkByUrl: vi.fn(), check: vi.fn() },
  messagesApi: { check: vi.fn() } }));
vi.mock('../auth/AuthContext.jsx', () => ({ useAuth: () => ({ isAuthenticated: false }) }));

beforeEach(() => vi.clearAllMocks());

it('shows incomplete extraction without a safe verdict and allows correction', async () => {
  checksApi.checkByUrl.mockResolvedValue({ status: 'INSUFFICIENT_CONTENT',
    recommendation: 'Оценка риска не рассчитана.', extractedListing: {
      title: 'Квартира в Алматы', description: '', price: 0, city: null,
      category: 'RENTAL', sourceUrl: 'https://krisha.kz/a/show/123', imageUrls: []
    } });
  const user = userEvent.setup();
  render(<MemoryRouter><CheckPage /></MemoryRouter>);
  await user.type(screen.getByLabelText(/Ссылка на объявление/), 'https://krisha.kz/a/show/123');
  await user.click(screen.getByRole('button', { name: 'Проверить объявление' }));
  expect(await screen.findByText('Недостаточно данных для проверки')).toBeInTheDocument();
  expect(messagesApi.check).not.toHaveBeenCalled();
  expect(screen.getByText('Описание не извлечено')).toBeInTheDocument();
  expect(screen.queryByText('Оценка по правилам')).not.toBeInTheDocument();
  expect(screen.queryByText(/оценка обученной модели/)).not.toBeInTheDocument();
  await user.click(screen.getByRole('button', { name: 'Дополнить данные вручную' }));
  expect(screen.getByLabelText(/Заголовок/)).toHaveValue('Квартира в Алматы');
  expect(screen.queryByText('Недостаточно данных для проверки')).not.toBeInTheDocument();
});

const url = 'https://krisha.kz/a/show/123';
const low = { level: 'LOW', score: 0, signals: [], recommendation: 'Низкий риск',
  ai: { model: { score: 20, contributions: [] }, nextSteps: [] } };
const warning = { model: { score: 32, contributions: [] }, nextSteps: [],
  warning: { weight: 90, reason: 'Запрашивают CVV' } };

async function submitBoth() {
  const user = userEvent.setup();
  render(<MemoryRouter><CheckPage /></MemoryRouter>);
  await user.type(screen.getByLabelText(/Ссылка на объявление/), url);
  await user.type(screen.getByLabelText(/Сообщение собеседника/), 'Продиктуйте CVV');
  await user.click(screen.getByRole('button', { name: 'Проверить объявление и сообщение' }));
  return user;
}

it('keeps private chat out of the listing and prioritizes a warning over a low score', async () => {
  checksApi.checkByUrl.mockResolvedValue(low);
  messagesApi.check.mockResolvedValue(warning);
  const user = await submitBoth();
  expect(await screen.findByText('Приостановите сделку')).toBeVisible();
  expect(screen.getByText('Нужна ручная проверка')).toBeVisible();
  expect(screen.queryByText('Низкий риск')).toBeNull();
  expect(checksApi.checkByUrl).toHaveBeenCalledWith({ url, category: 'RENTAL' });
  expect(messagesApi.check).toHaveBeenCalledWith('Продиктуйте CVV');
  expect(screen.getByRole('region', { name: 'Анализ сообщения собеседника' })).toBeVisible();
  await user.clear(screen.getByLabelText(/Сообщение собеседника/));
  expect(screen.queryByText('Приостановите сделку')).toBeNull();
});

it('preserves chat analysis when the listing fails', async () => {
  checksApi.checkByUrl.mockRejectedValue(new Error('Страница недоступна'));
  messagesApi.check.mockResolvedValue(warning);
  await submitBoth();
  expect(await screen.findByText('Запрашивают CVV')).toBeVisible();
  expect(screen.getByText(/Доступен только анализ сообщения/)).toBeVisible();
  expect(screen.queryByText('Оценка по правилам')).toBeNull();
});

it('keeps listing evidence if chat fails and avoids green recommendations', async () => {
  checksApi.checkByUrl.mockResolvedValue(low);
  messagesApi.check.mockRejectedValue(new Error('Таймаут'));
  await submitBoth();
  expect(await screen.findByText('Сообщение проверить не удалось')).toBeVisible();
  expect(screen.getByText('Оценка по правилам')).toBeVisible();
  expect(screen.queryByText('Низкий риск')).toBeNull();
});

it('keeps ambiguous chat scores out of the stop banner', async () => {
  checksApi.checkByUrl.mockResolvedValue(low);
  messagesApi.check.mockResolvedValue({ model: { score: 55, contributions: [] }, nextSteps: [] });
  await submitBoth();
  expect(await screen.findByText('Неоднозначная оценка')).toBeVisible();
  expect(screen.getByText('Нужна ручная проверка')).toBeVisible();
  expect(screen.queryByText('Приостановите сделку')).toBeNull();
});

it('does not show an assessment when the marketplace blocks fetching', async () => {
  checksApi.checkByUrl.mockRejectedValue(new Error('Площадка блокирует загрузку (HTTP 403)'));
  const user = userEvent.setup();
  render(<MemoryRouter><CheckPage /></MemoryRouter>);
  await user.type(screen.getByLabelText(/Ссылка на объявление/), 'https://olx.kz/d/obyavlenie/test');
  await user.click(screen.getByRole('button', { name: 'Проверить объявление' }));
  expect(await screen.findByText(/Площадка блокирует/)).toBeInTheDocument();
  expect(screen.queryByText('Оценка по правилам')).not.toBeInTheDocument();
});
