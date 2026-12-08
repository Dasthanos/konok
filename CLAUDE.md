# Konok — проект для хакатона SmartNomad

## О проекте
Konok — сайт, где AI подбирает туристу местного гида в Кыргызстане под его бюджет.
Хакатон SmartNomad, тема: развитие туризма в Кыргызстане. Сдача: 11 декабря, 23:59.
Нужен работающий MVP, задеплоенный по ссылке, и README.md.

## Команда
- Дастан: бэкенд (этот репозиторий). Знает Java, только начал Spring Boot. Объясняй решения просто, на русском.
- Подруга: фронтенд на React (делает в Lovable), обращается к этому API.

## Как работает продукт
Две роли пользователей: TOURIST и GUIDE.

1. **Режим «С гидом».** Турист пишет запрос текстом («5 дней, лошади, юрты, $600, Нарын»).
   AI разбирает его в параметры (дни, бюджет, регион, интересы).
   Бэкенд через SQL отбирает гидов, у которых `pricePerDay * days <= budget` и регион подходит.
   AI ранжирует найденных гидов и пишет короткое объяснение, почему каждый подходит.
   Турист бронирует гида по его ФИКСИРОВАННОЙ цене. Торга и офферов нет.
2. **Оплата (симуляция escrow).** Реальных платежей нет. Статусы брони:
   `PAID_HELD` (оплачено, деньги заморожены) → `COMPLETED` (тур завершён, деньги выплачены гиду, минус 10% комиссии) или `CANCELLED` (возврат туристу).
3. **Режим «Самостоятельно».** Турист пишет запрос, AI строит маршрут по дням ТОЛЬКО из мест таблицы `places`. Места с `promoted = true` помечаются «Рекомендуем» (это реклама).
4. **Кабинет гида.** Гид редактирует свой профиль и цену, видит свои брони и может отметить тур завершённым.

## Стек
- Java 21, Spring Boot 3, Maven
- Spring Web, Spring Data JPA, Validation
- PostgreSQL (облачная, например Neon); строка подключения из переменных окружения
- AI: один HTTP-запрос к LLM API через `RestClient`, ключ в переменной окружения `AI_API_KEY`. Ответ модели просим в JSON.
- springdoc-openapi (Swagger UI на `/swagger-ui.html`), чтобы фронтенд видел все эндпоинты
- Деплой: Docker → Render

## Упрощения для MVP (специально)
- Без Spring Security. Простой вход: `POST /api/auth/login` по email возвращает пользователя с id и ролью; фронт передаёт `X-User-Id` в заголовке.
- CORS открыт для всех источников.
- Тестовые данные (15 гидов, 50 мест в разных областях) грузятся из `data.sql` или `CommandLineRunner`.
- AI НИКОГДА не придумывает гидов и места: в промпт передаются только записи из базы.

## Сущности
- `User`: id, name, email, role (TOURIST / GUIDE)
- `GuideProfile`: id, user, region, specialties, languages, pricePerDay, description, rating, phone
- `Place`: id, name, region, type, description, lat, lng, promoted
- `Booking`: id, tourist, guide, startDate, days, totalPrice, commission, status, createdAt
- `Review`: id, booking, rating, text

## API
- `POST /api/auth/login`
- `POST /api/match` — `{text}` → `{params, guides:[{guide, totalPrice, reason}]}`
- `GET /api/guides`, `GET /api/guides/{id}`
- `PUT /api/guides/me` — гид меняет профиль и цену
- `POST /api/bookings`, `GET /api/bookings/my`
- `GET /api/guide/bookings` — брони гида
- `POST /api/bookings/{id}/complete`, `POST /api/bookings/{id}/cancel`
- `POST /api/reviews`
- `POST /api/self-trip` — `{text}` → маршрут по дням с местами
- `GET /api/places`
- `GET /api/stats/regions` — брони и деньги по областям (для дашборда, если успеем)

## Правила работы
- Работаем маленькими шагами. Перед большим изменением сначала покажи план.
- После каждого шага: запусти приложение, проверь эндпоинт через curl, покажи результат.
- Структура пакетов: controller / service / repository / entity / dto.
- Контроллеры возвращают DTO, а не сущности.
- Не добавляй функции, о которых не просили.
- Ключи и пароли никогда не коммитим: только переменные окружения, `.env` в `.gitignore`.
