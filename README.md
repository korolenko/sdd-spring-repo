# sdd-spring-repo

CRUD REST API для задач. Схема базы создаётся Liquibase, доступ к данным идёт через Hibernate.

## Стек

- Java 17
- Spring Boot 3.5
- Spring Data JPA
- PostgreSQL 14
- Maven
- SpringDoc OpenAPI 2.8

## Запуск

Нужны JDK 17 или новее, Maven и Docker. `docker` должен быть в `PATH`.

```powershell
docker compose up -d
docker compose ps
docker exec sdd-spring-repo-postgres-1 pg_isready -U tasks -d tasks
mvn spring-boot:run
```

`docker compose up -d` поднимает PostgreSQL 14 из `docker-compose.yml`. Контейнер называется `sdd-spring-repo-postgres-1`, порт `5432`. `pg_isready` отвечает `accepting connections`, когда база готова принимать подключения. После этого запускается сервис.

Сервис слушает `http://localhost:8080`.

- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- OpenAPI: `http://localhost:8080/v3/api-docs`

Локальная база: `localhost:5432`, имя базы, пользователь и пароль — `tasks`. Для другого окружения задайте `TASKS_DB_URL`, `TASKS_DB_USERNAME` и `TASKS_DB_PASSWORD`.

## Docker

Образ и учётные данные заданы в `docker-compose.yml`: `postgres:14`, база `tasks`, пользователь `tasks`, пароль `tasks`.

Поднять базу и проверить, что она слушает порт:

```powershell
docker compose up -d
docker compose ps
docker exec sdd-spring-repo-postgres-1 pg_isready -U tasks -d tasks
```

Посмотреть строки, которые сервис записал в таблицу `task`:

```powershell
docker exec sdd-spring-repo-postgres-1 psql -U tasks -d tasks -c "SELECT id, title, status::text, priority::text, due_date, created_at FROM task ORDER BY created_at;"
```

Логи контейнера базы:

```powershell
docker logs -f sdd-spring-repo-postgres-1
```

Остановить и удалить контейнер вместе с сетью Compose:

```powershell
docker compose down
```

## API

| Метод | URL | Статус |
|---|---|---|
| GET | `/api/v1/tasks` | 200 |
| GET | `/api/v1/tasks/{id}` | 200 |
| POST | `/api/v1/tasks` | 201 |
| PUT | `/api/v1/tasks/{id}` | 200 |
| DELETE | `/api/v1/tasks/{id}` | 204 |

Список принимает `status`, `priority`, `search`, `dueDateBefore`, `page`, `size` и `sort`. По умолчанию страница `0`, размер `20`, сортировка `createdAt,desc`.

Создание задачи из PowerShell. JSON кладётся в файл UTF-8: прямая передача строки в `curl` теряет кавычки.

```powershell
$dir = Join-Path $env:TEMP "task-inserts"
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$utf8 = New-Object System.Text.UTF8Encoding $false
[System.IO.File]::WriteAllText("$dir\1.json", '{"title":"Подготовить отчёт","description":"Собрать цифры за декабрь","status":"NEW","priority":"HIGH","dueDate":"2026-12-20T18:00:00Z"}', $utf8)
[System.IO.File]::WriteAllText("$dir\2.json", '{"title":"Проверить API","description":"Пройти создание, чтение и список","status":"IN_PROGRESS","priority":"MEDIUM"}', $utf8)
[System.IO.File]::WriteAllText("$dir\3.json", '{"title":"Закрыть релиз","status":"DONE","priority":"LOW"}', $utf8)

curl.exe -sS -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/v1/tasks" -H "Content-Type: application/json; charset=utf-8" --data-binary "@$dir\1.json"
curl.exe -sS -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/v1/tasks" -H "Content-Type: application/json; charset=utf-8" --data-binary "@$dir\2.json"
curl.exe -sS -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/v1/tasks" -H "Content-Type: application/json; charset=utf-8" --data-binary "@$dir\3.json"
```

Успешный ответ — `201` и JSON созданной задачи.

Проверка, что строки попали в PostgreSQL:

```powershell
docker exec sdd-spring-repo-postgres-1 psql -U tasks -d tasks -c "SELECT id, title, status::text, priority::text, due_date, created_at FROM task ORDER BY created_at;"
```

Список через сервис:

```powershell
curl.exe -s http://localhost:8080/api/v1/tasks
```

## Тесты

```powershell
mvn test
```

Интеграционные тесты поднимают PostgreSQL 14 через Testcontainers, поэтому Docker должен быть запущен.

## OpenSpec

Текущее поведение API описано в `openspec/specs/tasks/spec.md`. Изменение, которым API был собран, лежит в `openspec/changes/archive/2026-12-18-add-task-crud-api`.
