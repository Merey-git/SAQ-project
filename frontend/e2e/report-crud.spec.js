import { expect, test } from '@playwright/test';

/**
 * Критический сценарий: новый пользователь регистрируется, проверяет объявление,
 * создаёт жалобу, находит её в списке, редактирует, удаляет и выходит.
 */
test('регистрация → проверка → жалоба: создание, поиск, изменение, удаление', async ({ page }) => {
  const unique = Date.now();
  const email = `e2e.${unique}@test.kz`;
  const title = `E2E квартира ${unique}`;

  // Регистрация
  await page.goto('/register');
  await page.getByLabel('Имя').fill('Тестовый пользователь');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel(/^Пароль/).fill('Secret123');
  await page.getByLabel('Повторите пароль').fill('Secret123');
  await page.getByRole('button', { name: 'Создать аккаунт' }).click();
  await expect(page).toHaveURL(/\/reports$/);

  // Проверка объявления по примеру
  await page.goto('/');
  await page.getByRole('tab', { name: 'По данным' }).click();
  await page.getByRole('button', { name: 'Подозрительное' }).click();
  await page.getByRole('button', { name: 'Проверить объявление' }).click();
  await expect(page.getByRole('meter', { name: 'Оценка риска' })).toBeVisible();
  await expect(page.getByText('Высокий риск', { exact: true })).toBeVisible();

  // Создание жалобы (клиентская валидация срабатывает до отправки)
  await page.goto('/reports/new');
  await page.getByRole('button', { name: 'Отправить жалобу' }).click();
  await expect(page.getByText('Укажите заголовок объявления')).toBeVisible();

  await page.getByLabel('Заголовок объявления').fill(title);
  await page.getByLabel('Категория').selectOption('RENTAL');
  await page.getByLabel('Город').fill('Алматы');
  await page.getByLabel('Цена, ₸').fill('100000');
  await page.getByLabel('Телефон продавца').fill('+7 701 555 44 33');
  await page.getByLabel('Что произошло').fill('Хозяин в другом городе, просит предоплату до просмотра');
  await page.getByRole('button', { name: 'Отправить жалобу' }).click();

  await expect(page.getByRole('heading', { level: 1, name: title })).toBeVisible();
  await expect(page.getByText('На рассмотрении')).toBeVisible();
  await expect(page.getByText('+7 701 *** ** 33')).toBeVisible();

  // Поиск в списке
  await page.goto('/reports');
  await page.getByLabel('Поиск').fill(String(unique));
  await expect(page.getByRole('link', { name: title })).toBeVisible();

  // Изменение
  await page.getByRole('link', { name: title }).click();
  await page.getByRole('link', { name: 'Изменить' }).click();
  await page.getByLabel('Цена, ₸').fill('90000');
  await page.getByRole('button', { name: 'Сохранить' }).click();
  await expect(page.getByText('Изменения сохранены')).toBeVisible();
  await expect(page.getByText(/90\s000\s₸/)).toBeVisible();

  // Удаление через диалог подтверждения
  await page.getByRole('button', { name: 'Удалить' }).click();
  const dialog = page.getByRole('dialog', { name: 'Удалить жалобу?' });
  await expect(dialog).toBeVisible();
  await dialog.getByRole('button', { name: 'Удалить' }).click();
  await expect(page).toHaveURL(/\/reports$/);
  await expect(page.getByText('Жалоба удалена')).toBeVisible();

  // Выход
  const menu = page.getByRole('button', { name: 'Меню' });
  if (await menu.isVisible()) await menu.click();
  await page.getByRole('button', { name: 'Выйти' }).click();
  await expect(page.getByRole('heading', { name: 'Вход' })).toBeVisible();
});

test('роли: пользователь не видит админ-раздел, администратор видит', async ({ page }) => {
  const login = async (email, password) => {
    await page.goto('/login');
    await page.getByLabel('Email').fill(email);
    await page.getByLabel('Пароль').fill(password);
    await page.getByRole('button', { name: 'Войти' }).click();
    await expect(page).toHaveURL(/\/reports/);
  };

  await login('user@saq.kz', 'User1234!');
  await page.goto('/admin/users');
  await expect(page.getByRole('heading', { name: 'Доступ запрещён' })).toBeVisible();

  await page.evaluate(() => localStorage.clear());
  await login('admin@saq.kz', 'Admin123!');
  await page.goto('/admin/users');
  await expect(page.getByRole('table')).toContainText('moderator@saq.kz');
});
