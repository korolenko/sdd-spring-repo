# Tasks

## 1. Каркас приложения

- [x] 1.1 Подключить в `pom.xml` родитель `spring-boot-starter-parent` `3.5.16`, Java 17 и зависимости `spring-boot-starter-web`, `spring-boot-starter-validation`, `spring-boot-starter-data-jpa`, `org.postgresql:postgresql`, `org.liquibase:liquibase-core`, `springdoc-openapi-starter-webmvc-ui` `2.8.17`, а для тестов — `spring-boot-starter-test` и Testcontainers `postgresql` и `junit-jupiter`. `groupId` `ru.korolenko.public` и `artifactId` `sdd-spring-repo` не менять. Проверка: `mvn -q dependency:tree` завершается успешно и показывает эти артефакты.
- [x] 1.2 Добавить `TasksApplication` в пакете `ru.korolenko.tasks`, `src/main/resources/application.yaml` и `docker-compose.yml`. В yaml вынести подключение в `TASKS_DB_URL`, `TASKS_DB_USERNAME` и `TASKS_DB_PASSWORD` с локальными значениями базы `tasks` / пользователь `tasks` / пароль `tasks`, включить `ddl-auto: validate`, `open-in-view: false`, `hibernate.jdbc.time_zone: UTC`, разбор неизвестных полей Jackson как ошибку и путь changelog `classpath:db/changelog/db.changelog-master.yaml`. Compose поднимает `postgres:14` с теми же именем базы и учётными данными на порту `5432`. Проверка: `mvn -q -DskipTests compile` проходит, а `docker compose config` показывает образ `postgres:14` и базу `tasks`.

## 2. Схема базы

- [x] 2.1 Добавить `db.changelog-master.yaml` и `changes/001-create-task.yaml`: типы `task_status` и `task_priority`, таблица `task` с колонками `id` (`uuid`, `DEFAULT gen_random_uuid()`), `title`, `description`, `status`, `priority`, `due_date`, `created_at`, `updated_at` и индексами по `status`, `priority` и `due_date`. В changeset включить откат, который удаляет индексы, таблицу и оба типа. Проверка: `TaskSchemaIT` на Testcontainers PostgreSQL 14 поднимает контекст, Liquibase применяет changelog, а `information_schema` содержит все восемь колонок; `mvn -q -Dtest=TaskSchemaIT test` проходит.

## 3. Доступ к данным

- [x] 3.1 Добавить `TaskStatus`, `TaskPriority`, сущность `Task` в `model.entity`, аудит UTC через `DateTimeProvider` в `config` и `TaskRepository`. `id` получает база: `@Generated(event = EventType.INSERT)`, без `@UuidGenerator`. Enum сохранять через `@JdbcTypeCode(SqlTypes.NAMED_ENUM)` в типы PostgreSQL. `createdAt` не обновляется. Проверка: `TaskPersistenceIT` сохраняет задачу без заданного `id`, читает UUID, оба enum и равные `createdAt` и `updatedAt` со смещением UTC; `mvn -q -Dtest=TaskPersistenceIT test` проходит.
- [x] 3.2 Добавить в `repository` спецификацию фильтров: равенство `status` и `priority`, поиск подстроки без учёта регистра по `title` и `description` с экранированием `\`, `%` и `_`, пустой `search` не сужает выборку, `dueDateBefore` сравнивается с `00:00:00Z` указанной даты. Проверка: `TaskQueryCriteriaTest` без базы проверяет экранирование и границу даты, `TaskFilterIT` на PostgreSQL подтверждает отбор задачи с `%` в названии, задачи до `2026-02-01` и исключение полуночи UTC и `null`; оба теста проходят через `mvn -q -Dtest=TaskQueryCriteriaTest,TaskFilterIT test`.

## 4. HTTP API

- [x] 4.1 Добавить `TaskWriteRequest`, `TaskResponse`, `TaskPageResponse`, отображение сущности и `TaskService` с созданием, чтением, полной заменой и удалением. `TaskController` публикует `POST /api/v1/tasks` (`201`), `GET /api/v1/tasks/{id}` (`200`), `PUT /api/v1/tasks/{id}` (`200`) и `DELETE /api/v1/tasks/{id}` (`204` без тела). Повторное создание даёт новый `id`. Замена сохраняет `id` и `createdAt`, очищает `description` и `dueDate` значением `null` и не делает `updatedAt` раньше прежнего. Отсутствие задачи — 404, текст содержит UUID. Проверка: методы `TaskApiIT` покрывают эти сценарии, `mvn -q -Dtest=TaskApiIT test` проходит.
- [x] 4.2 Добавить Bean Validation на записываемые поля и `@RestControllerAdvice` с телом `status`, `error`, `message`, `path`, `timestamp`. `fieldErrors` возвращать только для нарушений полей тела и перечислять каждое такое поле. Неверный JSON, лишнее поле, UUID не в формате, недопустимые `page`/`size`/`sort`/фильтр и 404 не содержат `fieldErrors`. `page`, `size` и `sort` разбирать в контроллере, не через `Pageable` Spring MVC: по умолчанию `0`, `20` и `createdAt,desc`; `size` больше `100` — 400. Проверка: `TaskApiIT` покрывает пустое и слишком длинное `title`, недопустимый статус, лишнее поле, пустое тело, плохой UUID на чтении, замене и удалении, повторное удаление и неверную пагинацию; `mvn -q -Dtest=TaskApiIT test` проходит.
- [x] 4.3 Реализовать `GET /api/v1/tasks`: страница из пяти полей `content`, `page`, `size`, `totalElements`, `totalPages`, фильтры по И и сортировка до разбиения на страницы. Допустимые поля сортировки — `id`, `title`, `status`, `priority`, `dueDate`, `createdAt`, `updatedAt`, несколько `sort` применяются по порядку запроса. Проверка: `TaskApiIT` покрывает значения по умолчанию, страницу `page=1&size=10` при 25 задачах, пустую страницу и пустой набор, сортировку `title,asc`, фильтры `status` и `priority`, поиск в другом регистре, буквальный `%`, пустой `search`, `dueDateBefore=2026-02-01` и 400 для плохого фильтра и сортировки; `mvn -q -Dtest=TaskApiIT test` проходит.

## 5. Описание API

- [x] 5.1 Пометить контроллер `@Tag` и операции `@Operation` с кодами 200, 201, 204, 400 и 404. Документ оставить на `/v3/api-docs`, UI — на `/swagger-ui/index.html`. Проверка: `TaskApiIT` получает `200` от обоих адресов, а тело `/v3/api-docs` содержит пути `/api/v1/tasks` и `/api/v1/tasks/{id}`; `mvn -q -Dtest=TaskApiIT test` проходит.

## 6. Сквозная проверка

- [x] 6.1 Прогнать весь набор тестов приложения. Проверка: `mvn test` завершается успешно.

## Workflow follow-up

- После реализации и ревью заархивировать изменение, чтобы требования `tasks` попали в основные спецификации.
