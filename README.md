# Saq — система выявления мошеннических объявлений

Добавлен ML-конвейер на опубликованных казахстанских сообщениях и отдельная
страница «SMS и переписка» (`/messages`). Модель обучается с нуля; синтетические
примеры в активное обучение не входят. Реальные объявления Krisha.kz загружены
отдельно без выдуманных меток мошенничества. Импорт: `python ml/import_kz_data.py`,
обучение: `python ml/train.py`. Источники, фактические метрики и ограничения:
[ml/README.md](ml/README.md). Модель экспериментальная.

**Saq** (каз. «бдительный») — full-stack веб-приложение, которое проверяет объявления казахстанских площадок (аренда, авто, товары, услуги) на признаки мошенничества, объясняет каждый найденный признак и собирает жалобы пользователей, которые проверяют модераторы.

Курс: Full Stack Development · Narxoz University, Digital Engineering · 2026

## Содержание

1. [Команда](#1-команда)
2. [Краткое описание](#2-краткое-описание)
3. [Проблема и целевые пользователи](#3-проблема-и-целевые-пользователи)
4. [Цель и задачи](#4-цель-и-задачи)
5. [Требования](#5-требования)
6. [Роли пользователей](#6-роли-пользователей)
7. [Основные сценарии](#7-основные-сценарии)
8. [Технологии и обоснование](#8-технологии-и-обоснование)
9. [Архитектура](#9-архитектура)
10. [Модули системы](#10-модули-системы)
11. [Модель данных (ER-диаграмма)](#11-модель-данных)
12. [API](#12-api)
13. [Локальный запуск](#13-локальный-запуск)
14. [Переменные окружения](#14-переменные-окружения)
15. [База данных: создание и начальные данные](#15-база-данных)
16. [Тесты](#16-тесты)
17. [Адрес системы](#17-адрес-системы)
18. [Тестовые учётные записи](#18-тестовые-учётные-записи)
19. [Ограничения и развитие](#19-ограничения-и-развитие)
20. [Вклад участников и работа с Git](#20-вклад-участников-и-работа-с-git)

---

## 1. Команда

| Участник | Роль в проекте | Зона ответственности |
|---|---|---|
| _ФИО 1_ | Backend-разработчик, тимлид | Аутентификация, безопасность, жалобы, модерация |
| _ФИО 2_ | Инженер данных / правила | Движок правил, словарь фраз, рыночные цены, датасет и метрики |
| _ФИО 3_ | Frontend-разработчик | React-интерфейс, компоненты, формы, доступность |
| _ФИО 4_ | QA / DevOps | Тесты (API, E2E), Docker, CI, документация |

> Замените ФИО перед сдачей. Подробный план коммитов — в разделе 20.

## 2. Краткое описание

Пользователь вставляет данные объявления или ссылку на него. Система применяет 10 независимых правил (цена ниже рынка, просьба о предоплате, новый аккаунт продавца, увод в мессенджер, повтор телефона и фото и др.), объединяет их в оценку риска 0–100 и показывает понятное объяснение. Зарегистрированные пользователи отправляют жалобы на мошеннические объявления; модератор подтверждает или отклоняет их. Телефоны из подтверждённых жалоб усиливают будущие проверки. Администратор управляет пользователями, словарём фраз и рыночными ценами — правила меняются без пересборки приложения.

![Проверка объявления](docs/screenshots/01-check.png)

## 3. Проблема и целевые пользователи

**Проблема.** Мошенничество на площадках объявлений — одна из самых массовых схем интернет-мошенничества в Казахстане: «аренда» квартир с задатком, продажа несуществующих авто «из Хоргоса», товары по предоплате, «работа на дому» со взносом. Жертва не знает признаков схемы и переводит деньги до встречи. Площадки модерируют объявления, но пользователь не получает объяснения, почему объявление подозрительное.

**Целевые пользователи:**
- покупатели и арендаторы, которые хотят проверить объявление до оплаты;
- модераторы (волонтёры, сотрудники площадок), которые разбирают жалобы;
- администраторы, которые поддерживают правила и справочники в актуальном состоянии.

## 4. Цель и задачи

**Цель:** снизить число случаев, когда пользователь переводит деньги мошеннику, за счёт объяснимой автоматической проверки объявления и базы подтверждённых жалоб.

**Задачи:**
1. Реализовать объяснимый движок правил с оценкой риска 0–100.
2. Дать пользователю регистрацию, вход и личную историю проверок.
3. Реализовать CRUD жалоб с поиском, фильтрами, сортировкой и пагинацией.
4. Реализовать модерацию жалоб и связь подтверждённых жалоб с проверками.
5. Дать администратору управление пользователями, словарём фраз и рыночными ценами.
6. Обеспечить безопасность: хеширование паролей, JWT, разграничение прав, хеширование телефонов.
7. Покрыть систему модульными, интеграционными, авторизационными и E2E-тестами.
8. Развернуть систему локально одной командой (Docker Compose).

## 5. Требования

### Функциональные

| ID | Требование | Реализация |
|---|---|---|
| F1 | Регистрация, вход, выход | `POST /auth/register`, `/auth/login`, `/auth/logout` (токен отзывается), страницы `/register`, `/login` |
| F2 | Роли и права | `USER`, `MODERATOR`, `ADMIN`; проверка в `SecurityConfig`, `@PreAuthorize` и в сервисах |
| F3 | CRUD главной сущности | Жалобы `ScamReport`: создание, просмотр, изменение, удаление (`/reports`) |
| F4 | Связанные данные | Пользователь 1:N жалобы (автор), пользователь 1:N жалобы (модератор), пользователь 1:N проверки; подтверждённые жалобы влияют на правило `REPEATED_PHONE` |
| F5 | Поиск и фильтры | Поиск `q`, фильтры `status`, `category`, `mine`, сортировка `sort`, пагинация `page/size` |
| F6 | Валидация на клиенте и сервере | `src/utils/validation.js` повторяет правила Bean Validation в DTO; ошибки сервера показываются у полей |
| F7 | Состояния интерфейса | Загрузка, успех (уведомления), пустой список, ошибки валидации, ошибка API с кнопкой «Повторить» |
| F8 | Администрирование | `/admin`: сводка, пользователи (роль, блокировка, удаление), словарь фраз, рыночные цены |

Дополнительно: проверка объявления без входа, проверка по ссылке (с защитой от SSRF), публичная статистика и метрики качества правил (Precision/Recall/F1).

### Нефункциональные

- **Безопасность:** BCrypt для паролей; JWT HS256 с отзывом при выходе; блокировка входа после 5 неудачных попыток на 15 минут; телефоны только как солёный SHA-256 и маска; секреты только в переменных окружения; ORM и параметризованные запросы; ответы об ошибках без стек-трейсов.
- **Надёжность:** схема БД только через миграции Liquibase; ограничения целостности (NOT NULL, UNIQUE, FK, CHECK); транзакции в сервисах.
- **Производительность:** индексы по внешним ключам, статусу, телефону и дате; пагинация не более 50 записей; кеш словаря фраз.
- **Доступность:** семантическая разметка, подписи у всех полей, связь ошибок с полями (`aria-invalid`, `aria-describedby`), работа с клавиатуры, ссылка «Перейти к содержимому», `aria-live` для уведомлений.
- **Адаптивность:** интерфейс от 360 px; таблицы на телефоне превращаются в карточки.
- **Наблюдаемость:** у каждого запроса есть `X-Request-Id`, он попадает в логи и в ответ об ошибке.

## 6. Роли пользователей

| Возможность | Гость | USER | MODERATOR | ADMIN |
|---|:-:|:-:|:-:|:-:|
| Проверить объявление, статистика, описание правил | ✓ | ✓ | ✓ | ✓ |
| История своих проверок | | ✓ | ✓ | ✓ |
| Создать жалобу; изменить и удалить свою, пока она не рассмотрена | | ✓ | ✓ | ✓ |
| Видеть подтверждённые жалобы всех и свои | | ✓ | ✓ | ✓ |
| Видеть все жалобы и все проверки, модерировать | | | ✓ | ✓ |
| Удалить любую жалобу | | | | ✓ |
| Пользователи, словарь фраз, рыночные цены | | | | ✓ |

Новые пользователи всегда получают роль `USER`; роль меняет только администратор (себе — нельзя).

## 7. Основные сценарии

1. **Проверка объявления.** Гость вводит данные или ссылку → видит оценку риска, найденные признаки с объяснением и рекомендацию.
2. **Жалоба.** Пользователь регистрируется → создаёт жалобу (риск рассчитывается автоматически) → находит её в списке → редактирует → при необходимости удаляет.
3. **Модерация.** Модератор открывает очередь новых жалоб → подтверждает (жалоба становится видна всем, телефон усиливает проверки) или отклоняет с комментарием.
4. **Администрирование.** Администратор добавляет фразу «криптой» к правилу «Просит предоплату» — следующие проверки сразу её учитывают; меняет роли, блокирует пользователей (их токены перестают работать).

```mermaid
flowchart LR
  G([Гость]) --> C[Проверить объявление]
  G --> R[Регистрация / вход]
  U([USER]) --> C
  U --> J[CRUD своих жалоб]
  U --> H[История проверок]
  M([MODERATOR]) --> Q[Очередь жалоб: подтвердить / отклонить]
  M --> AC[Все проверки]
  A([ADMIN]) --> US[Пользователи и роли]
  A --> PH[Словарь фраз]
  A --> MP[Рыночные цены]
  Q -. подтверждённый телефон .-> C
  PH -. фразы правил .-> C
  MP -. медианы цен .-> C
```

## 8. Технологии и обоснование

| Слой | Технология | Почему |
|---|---|---|
| Backend | Java 21, Spring Boot 3.3 | Команда изучала Java; Spring — промышленный стандарт со зрелой экосистемой (Security, Data JPA, Validation) |
| Безопасность | Spring Security, OAuth2 Resource Server (JWT HS256), BCrypt | Проверенная реализация вместо самописной; stateless-токены подходят для SPA |
| Данные | PostgreSQL 16, Spring Data JPA (Hibernate) | Надёжная реляционная СУБД; ORM исключает SQL-инъекции и даёт пагинацию из коробки |
| Миграции | Liquibase (SQL-changesets) | Версионированная схема и начальные данные, одинаковые для всех участников и тестов |
| Документация API | springdoc-openapi (Swagger UI) | Документация генерируется из кода и не устаревает |
| Разбор страниц | Jsoup | Безопасный HTML-парсер для проверки по ссылке |
| Frontend | React 18, Vite, React Router | Компонентный подход, быстрый dev-сервер, популярный стек |
| Тесты | JUnit 5, Mockito, MockMvc, H2; Vitest, Testing Library; Playwright | Модульные, API-, авторизационные и E2E-тесты |
| Инфраструктура | Docker Compose, Nginx, GitHub Actions | Запуск одной командой; Nginx раздаёт статику и проксирует API; CI на каждый PR |

## 9. Архитектура

Трёхуровневая архитектура: React SPA → REST API (Spring Boot, слои controller → service → repository) → PostgreSQL. В Docker браузер обращается только к Nginx: он отдаёт фронтенд и проксирует `/api` на backend, поэтому CORS не нужен.

```mermaid
flowchart TB
  subgraph Client["Браузер"]
    SPA["React SPA<br/>pages · components · AuthContext · api/client.js"]
  end
  subgraph Infra["Docker Compose"]
    NGINX["Nginx :80<br/>статика + reverse proxy /api"]
    subgraph Backend["Spring Boot :8080"]
      MW["Middleware<br/>RequestIdFilter · Spring Security (JWT)"]
      CTRL["Controllers / routes<br/>Auth · Check · Report · Moderation · Admin"]
      VAL["Validators<br/>Bean Validation · @KzPhone"]
      SRV["Services<br/>Auth · Report · ListingCheck · Phrase · MarketPrice · Stats"]
      ENG["Rules engine<br/>10 RiskRule + RiskScorer (noisy-OR)"]
      REPO["Repositories (Spring Data JPA)<br/>+ Specifications"]
      ERR["ApiExceptionHandler<br/>единый JSON ошибок"]
    end
    DB[("PostgreSQL<br/>миграции Liquibase")]
  end
  SPA -- "HTTP JSON, Bearer JWT" --> NGINX --> MW --> CTRL
  CTRL --> VAL
  CTRL --> SRV --> ENG
  SRV --> REPO --> DB
  ENG -. фразы, цены, история .-> REPO
  CTRL -. исключения .-> ERR
```

Скриншоты интерфейса: [docs/screenshots](docs/screenshots).

## 10. Модули системы

**Backend** (`backend/src/main/java/kz/narxoz/saq`):

| Пакет | Назначение |
|---|---|
| `config` | `SecurityConfig` (права, JWT, CORS, BCrypt), `AppProperties`, `FraudProperties`, `OpenApiConfig` |
| `middleware` | `RequestIdFilter` — идентификатор запроса и журнал запросов |
| `security` | `JwtService` (выпуск токенов), `RevocationAwareJwtDecoder` (отзыв, блокировка), `LoginAttemptService`, JSON-ответы 401/403 |
| `controller` | REST-эндпоинты, `PageRequests` (белый список сортировки), `ApiExceptionHandler` |
| `dto` | Запросы/ответы с правилами валидации; `ApiError`, `PageResponse` |
| `validation` | `@KzPhone` — проверка казахстанского номера |
| `service` | Бизнес-логика и правила доступа |
| `entity`, `repository` | JPA-сущности, репозитории, `ReportSpecifications` |
| `rules`, `model` | Движок правил: `RiskRule`, текстовые правила со словарём из БД, `RiskScorer` |
| `parser` | Загрузка и разбор страницы объявления, защита от SSRF (`UrlSafety`) |
| `evaluation` | Precision/Recall/F1 на размеченном датасете |

**Frontend** (`frontend/src`):

| Папка | Назначение |
|---|---|
| `config.js` | Единственное место настроек (адрес API из `VITE_API_URL`) |
| `api/` | `client.js` (токен, JSON, ошибки), `endpoints.js` (все адреса API) |
| `auth/` | `AuthContext` — вход, выход, роль, хранение сессии |
| `components/` | Переиспользуемые: `Layout`, `ProtectedRoute`, `FormField`, `Button`, `States` (загрузка/пусто/ошибка), `Pagination`, `ConfirmDialog`, `Toast`, `RiskMeter`, `Badges`, `ChecksTable`, `ModerationPanel` |
| `pages/` | Страницы: проверка, вход, регистрация, жалобы (список, форма, детали), мои проверки, статистика, правила, модерация, админ-раздел |
| `utils/` | Валидация, форматирование, справочники |

## 11. Модель данных

```mermaid
erDiagram
  APP_USER ||--o{ SCAM_REPORT : "автор (author_id, CASCADE)"
  APP_USER ||--o{ SCAM_REPORT : "модератор (moderator_id, SET NULL)"
  APP_USER ||--o{ CHECK_RECORD : "проверял (user_id, SET NULL)"

  APP_USER {
    bigint id PK
    varchar email UK "NOT NULL"
    varchar password_hash "BCrypt"
    varchar full_name "NOT NULL"
    varchar role "USER|MODERATOR|ADMIN"
    boolean enabled
    timestamptz created_at
  }
  SCAM_REPORT {
    bigint id PK
    bigint author_id FK "NOT NULL"
    bigint moderator_id FK
    varchar title "3-150"
    varchar category "RENTAL|CAR|GOODS|SERVICES"
    varchar city
    numeric price ">= 0"
    varchar description "10-2000"
    varchar source_url
    varchar phone_hash "SHA-256 + соль"
    varchar phone_masked
    varchar status "NEW|CONFIRMED|REJECTED"
    int risk_score "0-100"
    varchar risk_level
    varchar moderator_comment
    timestamptz created_at
    timestamptz updated_at
  }
  CHECK_RECORD {
    bigint id PK
    bigint user_id FK
    timestamptz created_at
    varchar category
    varchar title
    numeric price
    varchar phone_hash
    varchar image_hashes
    int score "0-100"
    varchar level
    varchar signal_codes
  }
  FRAUD_PHRASE {
    bigint id PK
    varchar rule_code "UK(rule_code, phrase)"
    varchar phrase
    varchar language "ru|kk|en"
    boolean active
    timestamptz created_at
  }
  MARKET_PRICE {
    bigint id PK
    varchar category "UK(category, city, segment)"
    varchar city "* = любой"
    varchar segment
    numeric median_price "> 0"
    timestamptz updated_at
  }
  REVOKED_TOKEN {
    varchar jti PK
    timestamptz expires_at
  }
```

Индексы: `scam_report(author_id, moderator_id, status, category, phone_hash, created_at)`, `check_record(user_id, phone_hash, created_at, level)`, `fraud_phrase(rule_code)`, `app_user(role)`, `revoked_token(expires_at)`. Миграции: `backend/src/main/resources/db/changelog/`.

## 12. API

Полная интерактивная документация: **Swagger UI** — `http://localhost:3000/swagger-ui.html` (Docker) или `http://localhost:8080/swagger-ui.html`. Кнопка **Authorize** принимает токен из ответа `/auth/login`. Описание OpenAPI в JSON: `/v3/api-docs`.

Базовый адрес: `/api/v1`. Приватные эндпоинты требуют заголовок `Authorization: Bearer <token>`.

| Метод | Адрес | Доступ | Описание · коды |
|---|---|---|---|
| POST | `/auth/register` | все | Регистрация · 201, 400, 409 |
| POST | `/auth/login` | все | Вход · 200, 401, 403 (заблокирован), 429 |
| POST | `/auth/logout` | вход | Отзыв токена · 204 |
| GET | `/auth/me` | вход | Текущий пользователь · 200, 401 |
| POST | `/checks` | все | Проверка по данным · 200, 400 |
| POST | `/checks/by-url` | все | Проверка по ссылке · 200, 400, 502 |
| GET | `/checks/my` | вход | Мои проверки (пагинация) |
| GET | `/checks` | MOD, ADMIN | Все проверки, фильтры `level`, `category` · 403 для USER |
| GET | `/stats`, `/evaluation` | все | Статистика, метрики качества |
| GET | `/reports` | вход | Список: `q`, `status`, `category`, `mine`, `page`, `size`, `sort` |
| GET | `/reports/{id}` | вход | Жалоба · 404, если нет или скрыта |
| POST | `/reports` | вход | Создать · 201 + `Location`, 400 |
| PUT | `/reports/{id}` | автор / ADMIN | Изменить · 200, 400, 403, 409 (уже рассмотрена) |
| DELETE | `/reports/{id}` | автор / ADMIN | Удалить · 204, 403, 409 |
| PATCH | `/moderation/reports/{id}` | MOD, ADMIN | Статус + комментарий · 200, 400, 403 |
| GET | `/admin/summary` | ADMIN | Сводка |
| GET, PATCH, DELETE | `/admin/users[/{id}]` | ADMIN | Пользователи · 409 при попытке изменить себя |
| GET, POST, PUT, DELETE | `/admin/phrases[/{id}]` | ADMIN | Словарь фраз · 201, 409 (дубликат) |
| GET, POST, PUT, DELETE | `/admin/market-prices[/{id}]` | ADMIN | Рыночные цены · 201, 409 |

**Формат списка** (одинаковый для всех списков):
```json
{ "content": [ ... ], "page": 0, "size": 10, "totalElements": 42, "totalPages": 5 }
```

**Формат ошибки** (одинаковый для всех ошибок, без стек-трейсов):
```json
{
  "timestamp": "2026-11-30T10:15:30Z", "status": 400, "error": "Bad Request",
  "message": "Проверьте правильность заполнения полей", "path": "/api/v1/reports",
  "requestId": "6f1c…", "fieldErrors": [ { "field": "title", "message": "Заголовок должен быть от 3 до 150 символов" } ]
}
```

Пример:
```bash
TOKEN=$(curl -s -X POST localhost:3000/api/v1/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"user@saq.kz","password":"User1234!"}' | jq -r .token)
curl -s "localhost:3000/api/v1/reports?q=квартира&status=CONFIRMED&page=0&size=5&sort=createdAt,desc" \
  -H "Authorization: Bearer $TOKEN"
```

## 13. Локальный запуск

### Вариант А — Docker Compose (рекомендуется для защиты)

Нужен Docker Desktop.

```bash
git clone <URL репозитория> saq && cd saq
cp .env.example .env        # Windows: copy .env.example .env — и задайте свои пароли/секреты
docker compose up --build
```

Откройте **http://localhost:3000**. Swagger: http://localhost:3000/swagger-ui.html. Остановить: `docker compose down` (данные сохраняются в томе `db-data`; удалить вместе с данными: `docker compose down -v`).

### Вариант Б — без Docker (для разработки)

Нужны JDK 21, Maven 3.9+, Node.js 20+, PostgreSQL 14+.

1. Создайте БД (pgAdmin или psql):
   ```sql
   CREATE USER saq WITH PASSWORD 'ваш_пароль';
   CREATE DATABASE saq OWNER saq;
   ```
2. Backend — задайте переменные окружения и запустите:
   ```bash
   cd backend
   # Linux/macOS
   export DB_URL=jdbc:postgresql://localhost:5432/saq DB_USER=saq DB_PASSWORD=ваш_пароль \
          JWT_SECRET=$(openssl rand -base64 48) FRAUD_HASH_SALT=любая-соль
   mvn spring-boot:run
   ```
   Windows PowerShell:
   ```powershell
   $env:DB_URL="jdbc:postgresql://localhost:5432/saq"; $env:DB_USER="saq"; $env:DB_PASSWORD="ваш_пароль"
   $env:JWT_SECRET="длинная-случайная-строка-не-короче-32-символов"; $env:FRAUD_HASH_SALT="любая-соль"
   mvn spring-boot:run
   ```
   В IntelliJ IDEA: Run → Edit Configurations → `SaqApplication` → Environment variables.
   Без PostgreSQL можно запустить с базой в памяти: профиль `h2` (`mvn spring-boot:run -Dspring-boot.run.profiles=h2`).
3. Frontend:
   ```bash
   cd frontend
   npm install
   npm run dev          # http://localhost:5173, запросы /api проксируются на :8080
   ```

## 14. Переменные окружения

| Переменная | Где | Назначение | Пример / по умолчанию |
|---|---|---|---|
| `DB_URL` | backend | JDBC-адрес PostgreSQL | `jdbc:postgresql://localhost:5432/saq` |
| `DB_USER`, `DB_PASSWORD` | backend, db | Учётные данные БД | — (обязательно задать) |
| `POSTGRES_DB` | db | Имя базы в Docker | `saq` |
| `JWT_SECRET` | backend | Ключ подписи JWT, ≥ 32 символов | — (обязательно задать) |
| `JWT_TTL_MINUTES` | backend | Срок жизни токена | `120` |
| `FRAUD_HASH_SALT` | backend | Соль хеширования телефонов | — (обязательно задать) |
| `CORS_ALLOWED_ORIGINS` | backend | Разрешённые адреса фронтенда | `http://localhost:3000,http://localhost:5173` |
| `SERVER_PORT` | backend | Порт backend | `8080` |
| `APP_PORT` | compose | Порт сайта на компьютере | `3000` |
| `VITE_API_URL` | frontend | Базовый адрес API | `/api/v1` |
| `VITE_PROXY_TARGET` | frontend (dev) | Куда Vite проксирует `/api` | `http://localhost:8080` |
| `E2E_BASE_URL` | E2E-тесты | Адрес запущенной системы | `http://localhost:3000` |

Файл `.env` с настоящими значениями **не коммитится** (`.gitignore`); в репозитории только `.env.example`.

## 15. База данных

Схема и начальные данные создаются **автоматически** миграциями Liquibase при старте backend:

| Файл | Содержимое |
|---|---|
| `db/changelog/changes/001-schema.sql` | 6 таблиц, PK, FK (CASCADE / SET NULL), UNIQUE, CHECK, индексы |
| `db/changelog/changes/002-seed.sql` | 4 тестовые учётные записи, 53 фразы словаря (ru/kk/en), 10 рыночных цен, 5 жалоб в разных статусах, 6 проверок |

Команды:
```bash
# создать пустую базу (один раз, без Docker)
psql -U postgres -c "CREATE USER saq WITH PASSWORD 'pass';" -c "CREATE DATABASE saq OWNER saq;"
# применить миграции и seed — просто запустить backend
cd backend && mvn spring-boot:run
# пересоздать базу в Docker с нуля
docker compose down -v && docker compose up --build
```

Все данные вымышленные; реальные персональные данные не используются. Телефоны хранятся только как солёный хеш и маска.

## 16. Тесты

| Тип | Что проверяет | Где | Команда |
|---|---|---|---|
| Модульные (backend) | Движок правил и формула риска, правила доступа к жалобам (Mockito), валидатор телефона, пагинация, парсер и SSRF-защита | `backend/src/test/.../service`, `validation`, `controller`, `parser` | `cd backend && mvn test` |
| Интеграционные / API | Эндпоинты + реальная БД (H2 в режиме PostgreSQL, те же миграции): CRUD жалоб, фильтры и пагинация, модерация, админ-раздел, проверки | `backend/src/test/.../api/*ApiTest` | `cd backend && mvn test` |
| Аутентификация и права | Регистрация (201/400/409), вход (401, 429), доступ без токена (401), роли (403), выход отзывает токен, блокировка пользователя | `AuthApiTest` | `cd backend && mvn test -Dtest=AuthApiTest` |
| Модульные (frontend) | Валидация форм, API-клиент, страницы: загрузка/пусто/ошибка/повтор, защищённые маршруты, ошибки полей с сервера | `frontend/src/**/*.test.*` | `cd frontend && npm test` |
| E2E (Playwright) | Регистрация → проверка → создание, поиск, изменение, удаление жалобы → выход; ограничения ролей. Десктоп и телефон | `frontend/e2e` | `docker compose up -d` затем `cd frontend && npx playwright install chromium && npm run test:e2e` |

### Результаты

| Набор | Тестов | Результат |
|---|---|---|
| Backend (JUnit) | 56 | _заполнить после `mvn test`_ |
| Frontend (Vitest) | 30 | 30 passed |
| E2E (Playwright, desktop + mobile) | 4 | 4 passed |

## 17. Адрес системы

Система разворачивается локально (требование курса 5.8): **http://localhost:3000** после `docker compose up --build`.

## 18. Тестовые учётные записи

| Роль | Email | Пароль |
|---|---|---|
| Администратор | `admin@saq.kz` | `Admin123!` |
| Модератор | `moderator@saq.kz` | `Moder123!` |
| Пользователь | `user@saq.kz` | `User1234!` |
| Пользователь 2 | `user2@saq.kz` | `User1234!` |

Учётные записи временные, только для проверки; в базе хранятся BCrypt-хеши.

## 19. Ограничения и развитие

**Ограничения сейчас:**
- Правила эвристические; их отдельный тест содержит 24 синтетических объявления. Модель сообщений обучена на отобранных опубликованных казахстанских текстах; ограничения и метрики — в `ml/README.md`.
- Проверка по ссылке разбирает общие метатеги страницы; у некоторых площадок данные подгружаются скриптами и не извлекаются.
- Фото сравниваются по адресу, а не по содержимому.
- Защита от подбора пароля хранится в памяти одного экземпляра сервера.
- Токен хранится в `localStorage` (уязвим при XSS; React экранирует вывод, но httpOnly-cookie надёжнее).

**Развитие:**
- Расширение реальной выборки сообщений и независимая разметка объявлений; проверка переносимости модели на объявления и сравнение с правилами на общем отложенном тесте.
- Анализ текста объявления языковой моделью как дополнительный признак.
- Перцептивный хеш фотографий; браузерное расширение и Telegram-бот (макеты в `frontend/public/mockups`).
- Refresh-токены в httpOnly-cookie, Redis для лимитов входа, деплой в облако с HTTPS.

## 20. Вклад участников и работа с Git

### Правила работы с репозиторием

- Ветка `main` — только рабочие версии; разработка в ветках `feature/<кратко>`; слияние через **Pull Request** с ревью другого участника и зелёным CI.
- Коммиты небольшие и осмысленные: `feat(reports): фильтр по статусу`, `fix(auth): 401 при отозванном токене`, `test(api): модерация жалоб`, `docs: ER-диаграмма`.
- **Нельзя** загружать проект одним коммитом — курс такой проект не принимает. У каждого участника должна быть своя история коммитов.
- Секреты не коммитятся: только `.env.example`.
- Преподавателю выдать доступ: Settings → Collaborators → Add people.

### Распределение работы (каждый коммитит свою часть и объясняет её на защите)

| Участник | Ветки | Файлы |
|---|---|---|
| ФИО 1 — backend, безопасность | `feature/auth`, `feature/reports`, `feature/moderation` | `config/SecurityConfig`, `security/*`, `middleware/*`, `entity/{User,ScamReport,RevokedToken}`, `service/{Auth,Report,UserAdmin}Service`, `controller/{Auth,Report,Moderation,AdminUser}Controller`, `ApiExceptionHandler`, `dto/*`, `AuthApiTest`, `ReportApiTest`, `ReportServiceTest` |
| ФИО 2 — данные и правила | `feature/rules-engine`, `feature/phrases-db`, `feature/market-prices` | `rules/*`, `model/*`, `parser/*`, `evaluation/*`, `service/{RiskScorer,ListingCheck,MarketPrice,Phrase,Fingerprint,Stats,DbPhraseProvider}`, `db/changelog/*`, `data/sample-listings.csv`, `RiskScorerTest`, `CheckApiTest`, `AdminApiTest` |
| ФИО 3 — frontend | `feature/ui-layout`, `feature/ui-reports`, `feature/ui-admin` | `frontend/src/components/*`, `pages/*`, `auth/*`, `api/*`, `styles.css`, `src/**/*.test.*` |
| ФИО 4 — QA и DevOps | `feature/docker`, `feature/ci`, `feature/e2e`, `docs/*` | `docker-compose.yml`, `*/Dockerfile`, `nginx.conf`, `.github/workflows/ci.yml`, `frontend/e2e/*`, `playwright.config.js`, `README.md`, `docs/*` |

Рекомендуемый порядок PR: 1) каркас backend + схема БД → 2) аутентификация → 3) движок правил и справочники → 4) жалобы и модерация → 5) каркас фронтенда → 6) страницы → 7) админ-раздел → 8) Docker и CI → 9) E2E и документация.
