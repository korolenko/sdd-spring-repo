# Design

## Context

Репозиторий — пустой Maven-модуль: `groupId` `ru.korolenko.public`, `artifactId` `sdd-spring-repo`, Java 17, без исходников и без родителя Spring Boot. Мотивация — в `proposal.md`. Внешнее поведение задаёт `specs/tasks/spec.md`.

Ограничения подхода: Spring Boot 3.x, Hibernate через Spring Data JPA, схема только через Liquibase, PostgreSQL 14+, SpringDoc OpenAPI 2.x, слои controller / service / repository / model.entity / dto / exception / config. Идентификатор — UUID, его выдаёт база.

## Goals / Non-Goals

**Goals:**

- Закрыть контракт `tasks` слоями, которые просили в запросе.
- Отдать владение схемой Liquibase, а Hibernate оставить на проверке уже созданной схемы.
- Проверить контракт на настоящем PostgreSQL, включая ENUM и границу `dueDateBefore`.

**Non-Goals:**

- Аутентификация, `PATCH`, мягкое удаление, переходы статуса.
- Переход на Spring Boot 4 и смена `groupId`.
- Полнотекстовый индекс и сохранение исходного смещения `dueDate` отдельной колонкой.

## Decisions

### Сборка и версии

Родитель — `spring-boot-starter-parent` `3.5.16`. Это последний открытый релиз линии 3.x; линия 4 вне запроса, хотя её поддержка уже сменила 3.5. Java остаётся 17.

Зависимости приложения: `spring-boot-starter-web`, `spring-boot-starter-validation`, `spring-boot-starter-data-jpa`, `org.postgresql:postgresql`, `org.liquibase:liquibase-core`. Документация — `org.springdoc:springdoc-openapi-starter-webmvc-ui` `2.8.17`: эта линия 2.8 собрана против Spring Boot 3.5, а 3.x SpringDoc рассчитан на Boot 4.

Тесты: `spring-boot-starter-test` и Testcontainers (`postgresql`, `junit-jupiter`). Версию Testcontainers берёт BOM Spring Boot.

Альтернатива Gradle отклонена: в репозитории уже есть `pom.xml`.

### Пакет и слои

Java-пакет — `ru.korolenko.tasks`. Сегмент `public` из `groupId` нельзя использовать: это ключевое слово. `groupId` и `artifactId` не меняются.

- `ru.korolenko.tasks` — `TasksApplication`
- `controller` — HTTP, разбор query, коды ответа
- `service` — правила выборки, пагинации и замены
- `repository` — `TaskRepository` и спецификации критериев
- `model` — enum статуса и приоритета; `model.entity` — сущность `Task`
- `dto` — запрос, ответ, страница и тело ошибки
- `exception` — отсутствие задачи, некорректный запрос, `@RestControllerAdvice`
- `config` — аудит времени и Jackson не требует отдельного класса, если хватает `application.yaml`; бин `DateTimeProvider` живёт в `config`

Один тип `TaskWriteRequest` обслуживает и `POST`, и `PUT`: набор записываемых полей один и тот же. Отдельные DTO разошлись бы без причины.

### Схема Liquibase

Главный changelog: `src/main/resources/db/changelog/db.changelog-master.yaml`. Он подключает `changes/001-create-task.yaml`.

PostgreSQL-типы `task_status` (`NEW`, `IN_PROGRESS`, `DONE`, `CANCELLED`) и `task_priority` (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`).

Таблица `task`:

| Колонка | Тип | Ограничение |
|---|---|---|
| `id` | `uuid` | PK, `DEFAULT gen_random_uuid()` |
| `title` | `varchar(255)` | NOT NULL |
| `description` | `text` | NULL |
| `status` | `task_status` | NOT NULL |
| `priority` | `task_priority` | NOT NULL |
| `due_date` | `timestamptz` | NULL |
| `created_at` | `timestamptz` | NOT NULL |
| `updated_at` | `timestamptz` | NOT NULL |

Индексы по `status`, `priority` и `due_date`. Имя таблицы в нижнем регистре: без кавычек PostgreSQL всё равно сложил бы `TASK` в `task`.

`spring.jpa.hibernate.ddl-auto=validate` и `spring.jpa.open-in-view=false`. Hibernate схему не создаёт и не меняет.

Альтернатива `varchar` плюс `CHECK` проще для будущих значений, но запрос прямо требует ENUM. Новое значение перечисления — отдельный changeset, не правка старого.

### Идентификатор и время

`id` не генерирует приложение. На поле стоит `@Generated(event = EventType.INSERT)`, колонка не входит в `INSERT`, после вставки Hibernate читает значение, которое подставил `gen_random_uuid()`. `@UuidGenerator` не используется: он создал бы UUID в JVM.

`createdAt` и `updatedAt` заполняет JPA Auditing. `createdAt` не обновляется. Провайдер времени возвращает `OffsetDateTime` в UTC, иначе аудит по умолчанию не соберёт тип со смещением.

`dueDate` хранится как `timestamptz`: сохраняется момент, а не исходное смещение клиента. Ответ всегда отдаёт `dueDate`, `createdAt` и `updatedAt` в UTC. Это совпадает со спецификацией и не требует второй колонки под смещение.

`hibernate.jdbc.time_zone=UTC`. Даты Jackson пишет строками ISO-8601, не массивом чисел.

### Отображение enum

На полях сущности: `@Enumerated(EnumType.STRING)`, `@JdbcTypeCode(SqlTypes.NAMED_ENUM)` и `columnDefinition` с именем PostgreSQL-типа. В базу уходит имя константы (`NEW`, а не ordinal).

### Запросы списка

`TaskRepository` расширяет `JpaRepository<Task, UUID>` и `JpaSpecificationExecutor<Task>`.

Критерии собираются в `repository` и соединяются по И:

- `status` и `priority` — равенство, если параметр передан;
- `search` после `trim` — `lower(title) LIKE` или `lower(description) LIKE`, шаблон `%текст%`, регистр не учитывается;
- символы `\`, `%` и `_` в тексте поиска экранируются, escape-символ — `\`;
- пустой `search` не добавляет условие;
- `dueDateBefore` — `due_date < дата T00:00:00Z`. `NULL` в SQL сам выпадает из такого сравнения.

Параметры страницы контроллер принимает сам и не использует готовый `Pageable` Spring MVC. У того максимальный `size` молча обрезается, а неизвестное поле сортировки превращается в 500. Здесь `page < 0`, `size < 1`, `size > 100`, неизвестное поле и направление кроме `asc`/`desc` дают 400 до обращения к базе. По умолчанию `page=0`, `size=20`, сортировка `createdAt,desc`. Несколько `sort` идут в порядке запроса. Допустимые поля: `id`, `title`, `status`, `priority`, `dueDate`, `createdAt`, `updatedAt`.

`Page<Task>` сжимается в `TaskPageResponse` с пятью полями контракта. Наружу не попадают `pageable`, `sort` и остальные свойства Spring.

### Запись и ошибки

`title` обрезается по краям. Пустое название и длина больше 255 не проходят Bean Validation. Пустые `description` и отсутствующее поле сохраняются как `null`.

`spring.jackson.deserialization.fail-on-unknown-properties=true`, поэтому `id`, `createdAt`, `updatedAt` и любое другое лишнее поле в теле дают 400.

`status` и `priority` в query читаются строками и разбираются вручную. Неверное значение — 400 с общим телом ошибки, а не ответ Spring по умолчанию. То же для даты `YYYY-MM-DD` и для UUID в пути.

`@RestControllerAdvice` собирает тело `status`, `error`, `message`, `path`, `timestamp`. `fieldErrors` добавляется только для нарушений полей тела (`MethodArgumentNotValidException`) и содержит каждое такое поле. Неизвестный JSON, неверный query, плохой UUID и 404 этого массива не получают. Текст 404 содержит запрошенный UUID.

Отсутствие задачи — отдельное исключение сервиса, его ловит advice и отдаёт 404. Повторное удаление идёт тем же путём: сервис сначала проверяет, что строка есть.

Сервисные методы записи и чтения обёрнуты в транзакцию; чтение — read-only.

### Документация API

SpringDoc публикует документ на `/v3/api-docs` и UI на `/swagger-ui/index.html`. На контроллере — `@Tag` и `@Operation` с кодами 200, 201, 204, 400 и 404, чтобы документ описывал оба пути контракта.

### Конфигурация запуска

`application.yaml` берёт URL, пользователя и пароль из `TASKS_DB_URL`, `TASKS_DB_USERNAME`, `TASKS_DB_PASSWORD`. Для локального запуска вместе с Compose подставлены значения `jdbc:postgresql://localhost:5432/tasks`, пользователь `tasks` и пароль `tasks`. Это пароль только локальной базы из Compose, не секрет окружения.

`docker-compose.yml` поднимает `postgres:14` с базой `tasks` и теми же учётными данными, порт `5432`.

Changelog Liquibase: `classpath:db/changelog/db.changelog-master.yaml`.

### Проверка

Приёмочные тесты — `@SpringBootTest` + `MockMvc` + Testcontainers PostgreSQL 14. Liquibase накатывает схему в контейнер, `ddl-auto` остаётся `validate`. Набор покрывает сценарии спецификации: CRUD, коды и тела ошибок, фильтры, экранирование поиска, границу `dueDateBefore`, пагинацию и сортировку, `/v3/api-docs` и `/swagger-ui/index.html`.

Отдельный узкий тест спецификации критериев проверяет экранирование `%`, `_`, `\` и границу даты без веб-слоя.

H2 не используется: PostgreSQL ENUM и `ILIKE`/`LIKE` с escape на нём не эквивалентны.

## Risks / Trade-offs

- [Hibernate `NAMED_ENUM` может не связать тип без подсказки диалекта] → приёмочный тест на запись и чтение статуса; SQL-тип остаётся ENUM, правка только в отображении JDBC.
- [`timestamptz` не хранит исходное смещение] → ответ нормализуется в UTC, контракт это фиксирует.
- [Поиск `LIKE '%текст%'` не использует btree] → на первом наборе данных приемлемо; `pg_trgm` не добавляем.
- [Testcontainers требует Docker] → без Docker приёмочные тесты не запускаются; подмена на H2 не делается.
- [Spring Boot 3.5.16 больше не на открытой поддержке] → остаёмся на 3.x, как просит запрос.
- [Локальный пароль `tasks` лежит в Compose и yaml] → он открывает только локальный контейнер; для другого окружения задаются переменные `TASKS_DB_*`.

## Migration Plan

Данных ещё нет. При старте приложения Liquibase создаёт типы и таблицу. Откат локального стенда — остановить приложение и удалить volume Compose. Откат changeset — удаление таблицы, индексов и двух ENUM-типов. Отдельной миграции существующих строк нет.

## Open Questions

Нет. Оставшиеся детали не меняют контракт, подход и разбиение задач.
