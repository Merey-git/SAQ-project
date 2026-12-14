// Клиентская валидация. Правила повторяют серверные (Bean Validation в DTO backend),
// поэтому пользователь видит ошибку сразу, а сервер всё равно проверяет данные ещё раз.

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const URL = /^https?:\/\/\S+$/;

/** Казахстанский номер: +7 7XX XXX XX XX, 8 7XX…, или 10 цифр. Пустое значение допустимо. */
export function isValidKzPhone(value) {
  if (!value || !value.trim()) return true;
  if (!/^[0-9+()\-\s]{10,20}$/.test(value)) return false;
  let digits = value.replace(/\D/g, '');
  if (digits.length === 11 && (digits.startsWith('7') || digits.startsWith('8'))) digits = digits.slice(1);
  return digits.length === 10 && digits.startsWith('7');
}

const len = (v) => (v ?? '').trim().length;
const isBlank = (v) => len(v) === 0;
const isNumber = (v) => v !== '' && v !== null && v !== undefined && !Number.isNaN(Number(v));

export function validateLogin({ email, password }) {
  const errors = {};
  if (isBlank(email)) errors.email = 'Укажите email';
  else if (!EMAIL.test(email.trim())) errors.email = 'Некорректный email';
  if (isBlank(password)) errors.password = 'Укажите пароль';
  return errors;
}

export function validateRegister({ email, password, confirmPassword, fullName }) {
  const errors = validateLogin({ email, password });
  if (!errors.password) {
    if (password.length < 8 || password.length > 64) errors.password = 'Пароль должен быть от 8 до 64 символов';
    else if (!/\p{L}/u.test(password) || !/\d/.test(password)) errors.password = 'Пароль должен содержать буквы и цифры';
  }
  if (confirmPassword !== password) errors.confirmPassword = 'Пароли не совпадают';
  if (isBlank(fullName)) errors.fullName = 'Укажите имя';
  else if (len(fullName) < 2 || len(fullName) > 80) errors.fullName = 'Имя должно быть от 2 до 80 символов';
  return errors;
}

export function validateReport(form) {
  const errors = {};
  if (isBlank(form.title)) errors.title = 'Укажите заголовок объявления';
  else if (len(form.title) < 3 || len(form.title) > 150) errors.title = 'Заголовок должен быть от 3 до 150 символов';
  if (!form.category) errors.category = 'Выберите категорию';
  if (isBlank(form.city)) errors.city = 'Укажите город';
  else if (len(form.city) > 60) errors.city = 'Город не длиннее 60 символов';
  if (form.price !== '' && (!isNumber(form.price) || Number(form.price) < 0)) {
    errors.price = 'Цена должна быть неотрицательным числом';
  }
  if (isBlank(form.description)) errors.description = 'Опишите, что произошло';
  else if (len(form.description) < 10 || len(form.description) > 2000) {
    errors.description = 'Описание должно быть от 10 до 2000 символов';
  }
  if (!isBlank(form.sourceUrl) && !URL.test(form.sourceUrl.trim())) {
    errors.sourceUrl = 'Ссылка должна начинаться с http:// или https://';
  }
  if (!isValidKzPhone(form.phone)) errors.phone = 'Телефон должен быть в формате +7 7XX XXX XX XX';
  return errors;
}

export function validateCheck(form) {
  const errors = {};
  if (!form.category) errors.category = 'Выберите категорию';
  if (isBlank(form.title)) errors.title = 'Укажите заголовок';
  else if (len(form.title) > 500) errors.title = 'Заголовок не длиннее 500 символов';
  if (form.price === '' || !isNumber(form.price) || Number(form.price) < 0) {
    errors.price = 'Укажите цену (0 — договорная)';
  }
  ['sellerAccountAgeDays', 'sellerActiveListings'].forEach((field) => {
    if (form[field] !== '' && (!Number.isInteger(Number(form[field])) || Number(form[field]) < 0)) {
      errors[field] = 'Целое неотрицательное число';
    }
  });
  if (!isValidKzPhone(form.phone)) errors.phone = 'Телефон должен быть в формате +7 7XX XXX XX XX';
  return errors;
}

export function validateCheckUrl({ url, category }) {
  const errors = {};
  if (isBlank(url)) errors.url = 'Вставьте ссылку на объявление';
  else if (!URL.test(url.trim())) errors.url = 'Ссылка должна начинаться с http:// или https://';
  if (!category) errors.category = 'Выберите категорию';
  return errors;
}

export function validatePhrase({ ruleCode, phrase, language }) {
  const errors = {};
  if (!ruleCode) errors.ruleCode = 'Выберите правило';
  if (isBlank(phrase)) errors.phrase = 'Укажите фразу';
  else if (len(phrase) < 2 || len(phrase) > 100) errors.phrase = 'Фраза должна быть от 2 до 100 символов';
  if (!['ru', 'kk', 'en'].includes(language)) errors.language = 'Выберите язык';
  return errors;
}

export function validateMarketPrice({ category, city, segment, medianPrice }) {
  const errors = {};
  if (!category) errors.category = 'Выберите категорию';
  if (isBlank(city)) errors.city = 'Укажите город или *';
  if (isBlank(segment)) errors.segment = 'Укажите сегмент';
  else if (!/^[a-z0-9-]{2,60}$/.test(segment.trim())) errors.segment = 'Латиница в нижнем регистре, цифры и дефис';
  if (!isNumber(medianPrice) || Number(medianPrice) < 1) errors.medianPrice = 'Цена должна быть больше нуля';
  return errors;
}

export const hasErrors = (errors) => Object.keys(errors).length > 0;
