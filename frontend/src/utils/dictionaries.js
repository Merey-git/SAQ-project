// Справочники для отображения: коды с сервера → понятные названия.

export const CATEGORIES = {
  RENTAL: 'Аренда жилья',
  CAR: 'Авто',
  GOODS: 'Товары',
  SERVICES: 'Услуги и работа'
};

export const LEVELS = {
  LOW: { name: 'Низкий', title: 'Низкий риск' },
  MEDIUM: { name: 'Средний', title: 'Средний риск' },
  HIGH: { name: 'Высокий', title: 'Высокий риск' }
};

export const STATUSES = {
  NEW: 'На рассмотрении',
  CONFIRMED: 'Подтверждена',
  REJECTED: 'Отклонена'
};

export const ROLES = {
  USER: 'Пользователь',
  MODERATOR: 'Модератор',
  ADMIN: 'Администратор'
};

export const LANGUAGES = { ru: 'Русский', kk: 'Қазақша', en: 'English' };

export const SIGNALS = {
  PRICE_BELOW_MARKET: { name: 'Цена ниже рынка', group: 'Цена', weight: '30–45',
    desc: 'Цена на 30% и больше ниже медианы похожих объявлений в том же городе.' },
  NEW_SELLER: { name: 'Новый аккаунт', group: 'Продавец', weight: '15–30',
    desc: 'Аккаунту продавца меньше двух недель; меньше трёх дней — сильный признак.' },
  LISTING_BURST: { name: 'Много объявлений сразу', group: 'Продавец', weight: '25',
    desc: 'Аккаунт моложе недели уже разместил 5 и больше объявлений.' },
  UNSAFE_PAYMENT_REQUEST: { name: 'Запрос кода или оплаты по ссылке', group: 'Текст', weight: '45–90',
    desc: 'Просьба ввести секретный код или перейти по ссылке для оплаты.' },
  PREPAYMENT_REQUEST: { name: 'Просит предоплату', group: 'Текст', weight: '35',
    desc: 'Оплата до просмотра или получения: «предоплата», «задаток», «алдын ала төлем».' },
  REMOTE_SELLER: { name: 'Не может встретиться', group: 'Текст', weight: '30',
    desc: 'Продавец или хозяин якобы в другом городе или за границей.' },
  TOO_GOOD_TO_BE_TRUE: { name: 'Нереальные обещания', group: 'Текст', weight: '30',
    desc: 'Гарантии одобрения, «без опыта», заработок в день.' },
  MESSENGER_REDIRECT: { name: 'Уводит в мессенджер', group: 'Текст', weight: '20',
    desc: 'Общение переносят туда, где нет защиты площадки.' },
  URGENCY_PRESSURE: { name: 'Торопит', group: 'Текст', weight: '15',
    desc: 'Давление срочностью, чтобы человек не успел проверить.' },
  REPEATED_PHONE: { name: 'Телефон уже встречался', group: 'Повторы', weight: '20–40',
    desc: 'Номер есть в подозрительных объявлениях или в подтверждённых жалобах.' },
  REPEATED_IMAGE: { name: 'Фото из других объявлений', group: 'Повторы', weight: '30',
    desc: 'Совпала ссылка или найден похожий снимок в другой проверке Saq.' }
};

export const signalName = (code) => SIGNALS[code]?.name ?? code;

export const EXAMPLES = {
  scam: {
    category: 'RENTAL', segment: '1-room', title: 'Уютная 1-комнатная у Есентай',
    description: 'Сдаю квартиру, сама нахожусь в другом городе, ключи отправлю после предоплаты. Пишите в WhatsApp',
    price: '120000', city: 'Алматы', sellerAccountAgeDays: '2', sellerActiveListings: '6', phone: '+7 701 123 45 67'
  },
  ok: {
    category: 'RENTAL', segment: '1-room', title: '1-комнатная квартира, мкр Аксай',
    description: 'Сдаю на длительный срок семье, просмотр в любое время, договор',
    price: '270000', city: 'Алматы', sellerAccountAgeDays: '900', sellerActiveListings: '1', phone: '+7 702 765 43 21'
  }
};
