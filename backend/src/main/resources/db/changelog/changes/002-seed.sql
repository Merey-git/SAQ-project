--liquibase formatted sql

--changeset saq:101-seed-users context:demo
--comment: Тестовые учётные записи (вымышленные). Пароли: Admin123!, Moder123!, User1234! — хранятся как BCrypt.
INSERT INTO app_user (email, password_hash, full_name, role, enabled, created_at) VALUES
    ('admin@saq.kz',     '$2a$10$zmS2W43687tj4Epi7w0lAOk2kgJ8aHTR6uu9lp3cNzY5b3FRl3uJm', 'Администратор Saq', 'ADMIN',     TRUE, CURRENT_TIMESTAMP - INTERVAL '30' DAY),
    ('moderator@saq.kz', '$2a$10$rEx1Rq4h2J6l5RM0YbHPEuHPHxWK3.h0BH/diKGmVjx.4csxiQz22', 'Модератор Айгерим', 'MODERATOR', TRUE, CURRENT_TIMESTAMP - INTERVAL '25' DAY),
    ('user@saq.kz',      '$2a$10$2Ib09DRm49.gMyI6Sniv1eaj23GYPZC1RltEGu8xtfmfklJ5x9nza', 'Пользователь Ержан', 'USER',     TRUE, CURRENT_TIMESTAMP - INTERVAL '20' DAY),
    ('user2@saq.kz',     '$2a$10$2Ib09DRm49.gMyI6Sniv1eaj23GYPZC1RltEGu8xtfmfklJ5x9nza', 'Пользователь Дана',  'USER',     TRUE, CURRENT_TIMESTAMP - INTERVAL '10' DAY);
--rollback DELETE FROM app_user WHERE email IN ('admin@saq.kz', 'moderator@saq.kz', 'user@saq.kz', 'user2@saq.kz');

--changeset saq:102-seed-phrases
--comment: Стартовый словарь фраз текстовых правил (русский, казахский, английский).
INSERT INTO fraud_phrase (rule_code, phrase, language, active, created_at) VALUES
    ('PREPAYMENT_REQUEST', 'предоплат', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('PREPAYMENT_REQUEST', 'задаток', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('PREPAYMENT_REQUEST', 'аванс', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('PREPAYMENT_REQUEST', 'переведите', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('PREPAYMENT_REQUEST', 'оплата вперед', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('PREPAYMENT_REQUEST', 'оплату вперед', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('PREPAYMENT_REQUEST', 'оплата услуг вперед', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('PREPAYMENT_REQUEST', 'взнос', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('PREPAYMENT_REQUEST', 'оплатить доставку', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('PREPAYMENT_REQUEST', 'оплата на карту до', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('PREPAYMENT_REQUEST', 'алдын ала төлем', 'kk', TRUE, CURRENT_TIMESTAMP),
    ('PREPAYMENT_REQUEST', 'алдын ала төлеу', 'kk', TRUE, CURRENT_TIMESTAMP),
    ('PREPAYMENT_REQUEST', 'кепілақы', 'kk', TRUE, CURRENT_TIMESTAMP),
    ('PREPAYMENT_REQUEST', 'аударыңыз', 'kk', TRUE, CURRENT_TIMESTAMP),
    ('MESSENGER_REDIRECT', 'whatsapp', 'en', TRUE, CURRENT_TIMESTAMP),
    ('MESSENGER_REDIRECT', 'вотсап', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('MESSENGER_REDIRECT', 'ватсап', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('MESSENGER_REDIRECT', 'вацап', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('MESSENGER_REDIRECT', 'telegram', 'en', TRUE, CURRENT_TIMESTAMP),
    ('MESSENGER_REDIRECT', 'телеграм', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('MESSENGER_REDIRECT', 'в личку', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('MESSENGER_REDIRECT', 'в лс', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('MESSENGER_REDIRECT', 'арқылы жазыңыз', 'kk', TRUE, CURRENT_TIMESTAMP),
    ('URGENCY_PRESSURE', 'срочно', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('URGENCY_PRESSURE', 'срочная продажа', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('URGENCY_PRESSURE', 'только сегодня', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('URGENCY_PRESSURE', 'последний день', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('URGENCY_PRESSURE', 'остался последний', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('URGENCY_PRESSURE', 'иначе отдам другим', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('URGENCY_PRESSURE', 'уезжаю', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('URGENCY_PRESSURE', 'тез арада', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('URGENCY_PRESSURE', 'шұғыл', 'kk', TRUE, CURRENT_TIMESTAMP),
    ('URGENCY_PRESSURE', 'бүгін ғана', 'kk', TRUE, CURRENT_TIMESTAMP),
    ('REMOTE_SELLER', 'в другом городе', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('REMOTE_SELLER', 'за границ', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('REMOTE_SELLER', 'ключи отправлю', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('REMOTE_SELLER', 'ключи вышлю', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('REMOTE_SELLER', 'договор вышлю', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('REMOTE_SELLER', 'отправлю казпочтой', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('REMOTE_SELLER', 'машина на стоянке в', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('REMOTE_SELLER', 'машина в хоргосе', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('REMOTE_SELLER', 'басқа қалада', 'kk', TRUE, CURRENT_TIMESTAMP),
    ('REMOTE_SELLER', 'шетелде', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('TOO_GOOD_TO_BE_TRUE', 'без отказа', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('TOO_GOOD_TO_BE_TRUE', 'гарантия одобрения', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('TOO_GOOD_TO_BE_TRUE', 'без опыта', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('TOO_GOOD_TO_BE_TRUE', '000 в день', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('TOO_GOOD_TO_BE_TRUE', 'тысяч в день', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('TOO_GOOD_TO_BE_TRUE', 'пассивный доход', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('TOO_GOOD_TO_BE_TRUE', '100% гарантия', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('TOO_GOOD_TO_BE_TRUE', 'по себестоимости', 'ru', TRUE, CURRENT_TIMESTAMP),
    ('TOO_GOOD_TO_BE_TRUE', 'тәжірибесіз', 'kk', TRUE, CURRENT_TIMESTAMP),
    ('TOO_GOOD_TO_BE_TRUE', 'кепілдік береміз', 'kk', TRUE, CURRENT_TIMESTAMP);
--rollback DELETE FROM fraud_phrase;

--changeset saq:103-seed-market-prices
--comment: Ориентировочные медианные цены (тенге) для прототипа. Заменяются медианами по собранному датасету.
INSERT INTO market_price (category, city, segment, median_price, updated_at) VALUES
    ('RENTAL', 'Алматы', '1-room', 280000, CURRENT_TIMESTAMP),
    ('RENTAL', 'Алматы', '2-room', 400000, CURRENT_TIMESTAMP),
    ('RENTAL', 'Астана', '1-room', 230000, CURRENT_TIMESTAMP),
    ('RENTAL', 'Астана', '2-room', 330000, CURRENT_TIMESTAMP),
    ('CAR', 'Алматы', 'toyota-camry-2018', 12500000, CURRENT_TIMESTAMP),
    ('CAR', 'Астана', 'toyota-camry-2018', 12300000, CURRENT_TIMESTAMP),
    ('CAR', 'Алматы', 'hyundai-accent-2020', 7500000, CURRENT_TIMESTAMP),
    ('CAR', 'Астана', 'hyundai-accent-2020', 7400000, CURRENT_TIMESTAMP),
    ('GOODS', '*', 'iphone-15-128', 380000, CURRENT_TIMESTAMP),
    ('GOODS', '*', 'ps5', 250000, CURRENT_TIMESTAMP);
--rollback DELETE FROM market_price;

--changeset saq:104-seed-reports context:demo
--comment: Демонстрационные жалобы (вымышленные, без реальных телефонов) в разных статусах.
INSERT INTO scam_report (author_id, moderator_id, title, category, city, price, description, source_url, status, risk_score, risk_level, moderator_comment, created_at, updated_at) VALUES
    ((SELECT id FROM app_user WHERE email = 'user@saq.kz'), (SELECT id FROM app_user WHERE email = 'moderator@saq.kz'),
     '1-комнатная квартира у Есентай за 120 000', 'RENTAL', 'Алматы', 120000,
     'Хозяйка «в другом городе», просила задаток 50 000 ₸ на карту до просмотра. После перевода перестала отвечать.',
     'https://example.kz/rent/demo-1', 'CONFIRMED', 72, 'HIGH', 'Схема с задатком подтверждена, объявление снято.',
     CURRENT_TIMESTAMP - INTERVAL '9' DAY, CURRENT_TIMESTAMP - INTERVAL '8' DAY),
    ((SELECT id FROM app_user WHERE email = 'user@saq.kz'), NULL,
     'iPhone 15 новый за 170 000', 'GOODS', 'Алматы', 170000,
     'Продавец требует оплату вперед и пишет только в WhatsApp, отказывается от встречи.',
     NULL, 'NEW', 55, 'MEDIUM', NULL,
     CURRENT_TIMESTAMP - INTERVAL '2' DAY, CURRENT_TIMESTAMP - INTERVAL '2' DAY),
    ((SELECT id FROM app_user WHERE email = 'user2@saq.kz'), (SELECT id FROM app_user WHERE email = 'moderator@saq.kz'),
     'Toyota Camry 2018 «растаможена» в Хоргосе', 'CAR', 'Астана', 6000000,
     'Продавец уезжает за границу, просит предоплату за доставку машины со стоянки.',
     'https://example.kz/auto/demo-2', 'CONFIRMED', 81, 'HIGH', 'Тот же текст встречался в других объявлениях.',
     CURRENT_TIMESTAMP - INTERVAL '6' DAY, CURRENT_TIMESTAMP - INTERVAL '5' DAY),
    ((SELECT id FROM app_user WHERE email = 'user2@saq.kz'), (SELECT id FROM app_user WHERE email = 'moderator@saq.kz'),
     'Ремонт квартир под ключ', 'SERVICES', 'Алматы', NULL,
     'Показалось подозрительным, что просят аванс 10%.',
     NULL, 'REJECTED', 35, 'MEDIUM', 'Аванс за материалы — обычная практика, признаков мошенничества нет.',
     CURRENT_TIMESTAMP - INTERVAL '4' DAY, CURRENT_TIMESTAMP - INTERVAL '3' DAY),
    ((SELECT id FROM app_user WHERE email = 'user2@saq.kz'), NULL,
     'Работа на дому 50 000 в день', 'SERVICES', 'Шымкент', NULL,
     'Без опыта, нужно оплатить «взнос за обучение». Пишут только в телеграм.',
     NULL, 'NEW', 68, 'HIGH', NULL,
     CURRENT_TIMESTAMP - INTERVAL '1' DAY, CURRENT_TIMESTAMP - INTERVAL '1' DAY);
--rollback DELETE FROM scam_report;

--changeset saq:105-seed-checks context:demo
--comment: Несколько демонстрационных проверок, чтобы статистика не была пустой.
INSERT INTO check_record (user_id, created_at, category, title, city, price, score, level, signal_codes) VALUES
    ((SELECT id FROM app_user WHERE email = 'user@saq.kz'), CURRENT_TIMESTAMP - INTERVAL '3' DAY, 'RENTAL', '1-комнатная квартира, Аксай', 'Алматы', 270000, 0, 'LOW', ''),
    ((SELECT id FROM app_user WHERE email = 'user@saq.kz'), CURRENT_TIMESTAMP - INTERVAL '3' DAY, 'RENTAL', 'Уютная квартира у Есентай', 'Алматы', 120000, 89, 'HIGH', 'PRICE_BELOW_MARKET,PREPAYMENT_REQUEST,REMOTE_SELLER,NEW_SELLER,LISTING_BURST,MESSENGER_REDIRECT'),
    (NULL, CURRENT_TIMESTAMP - INTERVAL '2' DAY, 'GOODS', 'PlayStation 5 новая', 'Астана', 110000, 79, 'HIGH', 'PRICE_BELOW_MARKET,PREPAYMENT_REQUEST,URGENCY_PRESSURE,REMOTE_SELLER'),
    (NULL, CURRENT_TIMESTAMP - INTERVAL '2' DAY, 'CAR', 'Hyundai Accent 2020', 'Алматы', 7300000, 0, 'LOW', ''),
    ((SELECT id FROM app_user WHERE email = 'user2@saq.kz'), CURRENT_TIMESTAMP - INTERVAL '1' DAY, 'GOODS', 'iPhone 15 подарок', 'Алматы', 250000, 44, 'MEDIUM', 'PRICE_BELOW_MARKET,MESSENGER_REDIRECT'),
    (NULL, CURRENT_TIMESTAMP - INTERVAL '5' HOUR, 'SERVICES', 'Кредит без отказа', 'Алматы', 0, 65, 'HIGH', 'TOO_GOOD_TO_BE_TRUE,PREPAYMENT_REQUEST,MESSENGER_REDIRECT');
--rollback DELETE FROM check_record;
