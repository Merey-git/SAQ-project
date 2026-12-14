import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { ADMIN, USER, jsonResponse, renderApp } from '../test/renderApp.jsx';

const REPORT = {
  id: 7, title: 'Квартира у Есентай', category: 'RENTAL', city: 'Алматы', price: 120000,
  description: 'Просили задаток', status: 'NEW', riskScore: 72, riskLevel: 'HIGH',
  author: { id: 3, fullName: 'Пользователь Ержан' }, createdAt: new Date().toISOString(),
  updatedAt: new Date().toISOString(), canEdit: true, canDelete: true
};

it.each([null, USER, { ...USER, role: 'MODERATOR' }, ADMIN])(
  'страница правил доступна по прямой ссылке и скрыта из меню (%#)', (user) => {
    renderApp('/rules', { user });
    expect(screen.getByRole('heading', { name: 'Как Saq оценивает риск' })).toBeVisible();
    expect(screen.getByRole('navigation').querySelector('a[href="/rules"]')).toBeNull();
  }
);

describe('Вход', () => {
  it('показывает ошибки клиентской валидации без запроса к серверу', async () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch');
    renderApp('/login');

    await userEvent.click(screen.getByRole('button', { name: 'Войти' }));

    expect(screen.getByText('Укажите email')).toBeInTheDocument();
    expect(screen.getByLabelText(/Email/)).toHaveAttribute('aria-invalid', 'true');
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('показывает ошибку сервера при неверном пароле', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(() =>
      jsonResponse({ status: 401, message: 'Неверный email или пароль' }, 401));
    renderApp('/login');

    await userEvent.type(screen.getByLabelText(/Email/), 'user@saq.kz');
    await userEvent.type(screen.getByLabelText(/Пароль/), 'wrong');
    await userEvent.click(screen.getByRole('button', { name: 'Войти' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Неверный email или пароль');
  });
});

describe('Защищённые страницы', () => {
  it('гостя отправляют на вход', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(() => new Promise(() => {}));
    renderApp('/reports');
    expect(await screen.findByRole('heading', { name: 'Вход' })).toBeInTheDocument();
  });

  it('пользователь без роли ADMIN видит «Доступ запрещён»', async () => {
    renderApp('/admin/users', { user: USER });
    expect(await screen.findByRole('heading', { name: 'Доступ запрещён' })).toBeInTheDocument();
  });

  it('меню показывает админ-раздел только администратору', () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(() => new Promise(() => {}));
    renderApp('/stats', { user: ADMIN });
    expect(screen.getByRole('link', { name: 'Админ' })).toBeInTheDocument();
  });
});

describe('Список жалоб', () => {
  it('показывает загрузку, затем данные с сервера', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(() =>
      jsonResponse({ content: [REPORT], page: 0, size: 10, totalElements: 1, totalPages: 1 }));
    renderApp('/reports', { user: USER });

    expect(screen.getByRole('status')).toHaveTextContent('Загружаем жалобы');
    const table = await screen.findByRole('table');
    expect(within(table).getByRole('link', { name: 'Квартира у Есентай' })).toHaveAttribute('href', '/reports/7');
    expect(within(table).getByText('На рассмотрении')).toBeInTheDocument();
  });

  it('показывает пустое состояние', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(() =>
      jsonResponse({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 }));
    renderApp('/reports', { user: USER });
    expect(await screen.findByRole('heading', { name: 'Жалоб пока нет' })).toBeInTheDocument();
  });

  it('показывает ошибку и повторяет запрос', async () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch')
      .mockImplementationOnce(() => jsonResponse({ status: 500, message: 'Внутренняя ошибка сервера' }, 500))
      .mockImplementation(() => jsonResponse({ content: [REPORT], page: 0, size: 10, totalElements: 1, totalPages: 1 }));
    renderApp('/reports', { user: USER });

    expect(await screen.findByText('Внутренняя ошибка сервера')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Повторить' }));
    expect(await screen.findByRole('table')).toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });
});

describe('Форма жалобы', () => {
  it('ошибки сервера отображаются у полей', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(() => jsonResponse({
      status: 400, message: 'Проверьте правильность заполнения полей',
      fieldErrors: [{ field: 'city', message: 'Город не длиннее 60 символов' }]
    }, 400));
    renderApp('/reports/new', { user: USER });

    await userEvent.type(screen.getByLabelText(/Заголовок объявления/), 'Квартира');
    await userEvent.selectOptions(screen.getByLabelText(/Категория/), 'RENTAL');
    await userEvent.type(screen.getByLabelText(/Город/), 'Алматы');
    await userEvent.type(screen.getByLabelText(/Что произошло/), 'Просили предоплату до просмотра');
    await userEvent.click(screen.getByRole('button', { name: 'Отправить жалобу' }));

    expect(await screen.findByText('Город не длиннее 60 символов')).toBeInTheDocument();
    expect(screen.getByRole('alert')).toHaveTextContent('Проверьте правильность');
  });
});

describe('Проверка объявления', () => {
  it('показывает оценку риска и признаки', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(() => jsonResponse({
      checkId: 1, score: 89, level: 'HIGH', levelLabel: 'Высокий', recommendation: 'Не переводите деньги',
      signals: [{ code: 'PREPAYMENT_REQUEST', weight: 35, reason: 'Требуется оплата («предоплат»)' }],
      checkedAt: new Date().toISOString()
    }));
    renderApp('/');

    await userEvent.click(screen.getByRole('tab', { name: 'По данным' }));
    await userEvent.click(screen.getByRole('button', { name: 'Подозрительное' }));
    await userEvent.click(screen.getByRole('button', { name: 'Проверить объявление' }));

    expect(await screen.findByText('89')).toBeInTheDocument();
    expect(screen.getByText('Просит предоплату')).toBeInTheDocument();
    await waitFor(() => expect(screen.getByRole('meter')).toHaveAttribute('aria-valuenow', '89'));
  });
});
