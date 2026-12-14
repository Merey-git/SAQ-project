import { describe, expect, it } from 'vitest';
import { isValidKzPhone, validateCheck, validateMarketPrice, validateRegister, validateReport } from './validation.js';

describe('isValidKzPhone', () => {
  it.each(['+7 701 123 45 67', '87011234567', '7011234567', '+7 (777) 000-11-22', ''])('принимает %s', (phone) => {
    expect(isValidKzPhone(phone)).toBe(true);
  });
  it.each(['12345', '+1 202 555 0101', '8 495 123 45 67', 'abc7011234567'])('отклоняет %s', (phone) => {
    expect(isValidKzPhone(phone)).toBe(false);
  });
});

describe('validateRegister', () => {
  it('требует буквы и цифры в пароле и совпадение паролей', () => {
    const errors = validateRegister({ email: 'a@b.kz', password: 'onlyletters', confirmPassword: 'x', fullName: 'Ая' });
    expect(errors.password).toMatch(/буквы и цифры/);
    expect(errors.confirmPassword).toBeDefined();
    expect(errors.fullName).toBeUndefined();
  });
  it('пропускает корректные данные', () => {
    expect(validateRegister({ email: 'a@b.kz', password: 'Secret123', confirmPassword: 'Secret123', fullName: 'Айгерим' }))
      .toEqual({});
  });
});

describe('validateReport', () => {
  const valid = { title: 'Квартира', category: 'RENTAL', city: 'Алматы', price: '', description: 'Просили предоплату',
    sourceUrl: '', phone: '' };
  it('принимает корректную жалобу', () => {
    expect(validateReport(valid)).toEqual({});
  });
  it('повторяет серверные ограничения', () => {
    const errors = validateReport({ ...valid, title: 'ab', category: '', description: 'коротко', price: '-1',
      sourceUrl: 'ftp://x', phone: '123' });
    expect(Object.keys(errors).sort()).toEqual(['category', 'description', 'phone', 'price', 'sourceUrl', 'title']);
  });
});

describe('validateCheck и validateMarketPrice', () => {
  it('цена обязательна при проверке', () => {
    expect(validateCheck({ category: 'GOODS', title: 'Телефон', price: '', sellerAccountAgeDays: '',
      sellerActiveListings: '', phone: '' }).price).toBeDefined();
  });
  it('сегмент — латиница в нижнем регистре', () => {
    const errors = validateMarketPrice({ category: 'GOODS', city: '*', segment: 'Bad Segment', medianPrice: '0' });
    expect(errors.segment).toBeDefined();
    expect(errors.medianPrice).toBeDefined();
  });
});
