import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import MessageCheckPage from './MessageCheckPage.jsx';
import { messagesApi } from '../api/endpoints.js';

vi.mock('../api/endpoints.js', () => ({ messagesApi: { model: vi.fn(), check: vi.fn() } }));

beforeEach(() => {
  vi.clearAllMocks();
  messagesApi.model.mockResolvedValue({ trainCount: 159, testCount: 49,
    metrics: { total: 49, assessed: 36, abstained: 13, confusionMatrix: { fn: 9, fp: 0 } } });
});

it('submits a message and distinguishes abstention from a safe verdict', async () => {
  messagesApi.check.mockResolvedValue({ model: { score: null, contributions: [] },
    nextSteps: ['Проверьте отправителя'], disagreement: false, limitation: 'Экспериментальная модель' });
  const user = userEvent.setup();
  render(<MessageCheckPage />);
  await user.type(screen.getByLabelText(/Текст сообщения/), 'Неизвестное сообщение');
  await user.click(screen.getByRole('button', { name: 'Проверить сообщение' }));
  expect(await screen.findByText(/Недостаточно данных/)).toBeInTheDocument();
  expect(messagesApi.check).toHaveBeenCalledWith('Неизвестное сообщение');
  expect(screen.getByText(/Синтетические примеры в этой модели не используются/)).toBeInTheDocument();
});

it('displays backend failure without fabricating an assessment', async () => {
  messagesApi.check.mockRejectedValue(new Error('Сервер недоступен'));
  const user = userEvent.setup();
  render(<MessageCheckPage />);
  await user.type(screen.getByLabelText(/Текст сообщения/), 'Проверьте текст');
  await user.click(screen.getByRole('button', { name: 'Проверить сообщение' }));
  await waitFor(() => expect(screen.getByText('Сервер недоступен')).toBeInTheDocument());
  expect(screen.queryByText(/оценка обученной модели/)).not.toBeInTheDocument();
});
