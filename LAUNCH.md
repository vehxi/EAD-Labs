# Лабораторная работа 7 — как запустить

## Порядок запуска (в двух терминалах)

### 0. PostgreSQL (один раз)

База `kafedra_db` должна быть поднята:

```bash
brew services start postgresql@16
```

Проверка:

```bash
psql -h 127.0.0.1 -U postgres -d kafedra_db -c "SELECT count(*) FROM teachers;"
```

> Если операции записи падают с ошибкой `could not load library ... plpgsql.dylib` —
> версии запущенного сервера и библиотек разъехались после обновления homebrew.
> Лечится перезапуском: `brew services restart postgresql@16`.

### 1. Сервер (терминал 1)

```bash
cd kafedra-server
./mvnw compile exec:java
```

Признак успешного запуска: `HTTP сервер запущен: http://127.0.0.1:8080/v1/teachers`
Остановка: `Ctrl+C`.

### 2. Клиент (терминал 2)

```bash
cd kafedra-client
./mvnw javafx:run
```

Вход: **логин `admin`, пароль `111`** (проверяется функцией `authenticate_user` в БД).

Дальше: вкладка **«Преподаватели»** — список грузится по API через `TableView`,
кнопки «Добавить» (POST), «Редактировать» (PUT), «Удалить» (DELETE, мягкое через `is_deleted`),
двойной клик по строке — карточка преподавателя (GET по ID).

## Проверка сервера без клиента (curl)

```bash
# список всех
curl http://127.0.0.1:8080/v1/teachers

# по ID
curl http://127.0.0.1:8080/v1/teachers/6

# список по параметру (кафедра)
curl "http://127.0.0.1:8080/v1/teachers?sectionId=6"

# создание (возвращает 201 и объекта с присвоенным id)
curl -X POST http://127.0.0.1:8080/v1/teachers \
  -H "Content-Type: application/json" \
  -d '{"fullName":"Тестов Тест Тестович","position":"Доцент","academicDegree":"Кандидат наук","email":"test@example.com"}'

# изменение (подставить свой id)
curl -X PUT http://127.0.0.1:8080/v1/teachers/43 \
  -H "Content-Type: application/json" \
  -d '{"fullName":"Тестов Тестер Тестович","position":"Профессор","email":"test@example.com"}'

# удаление (204, запись помечается is_deleted = TRUE)
curl -X DELETE http://127.0.0.1:8080/v1/teachers/43
```

## Что демонстрирует лабу

- Список в `TableView` появляется только при запущенном сервере — данные идут
  по HTTP (`GET /v1/teachers`), а не напрямую из БД.
- Заглушил сервер → вкладка «Преподаватели» падает с `Connection refused`,
  при этом вкладки «Кафедры»/«Дисциплины» работают (их DAO — прямой JDBC).
- В `TeacherDAO` виден весь паттерн из методички: `HttpRequest` → `client.send()`
  (синхронно) → проверка `statusCode()` → `mapper.readValue(...)` /
  `new TypeReference<List<Teacher>>() {}` / `mapper.writeValueAsString(...)`.

## Если что-то не так

| Симптом | Причина / решение |
|---|---|
| `Address already in use` при старте сервера | порт 8080 занят старым процессом: найти `lsof -ti :8080 -sTCP:LISTEN` и убить PID |
| `Connection refused` в клиенте | сервер не запущен (шаг 1) |
| `No suitable driver found` | драйвер регистрируется в `DatabaseHandler` через `Class.forName` — пересобрать (`./mvnw compile`) |
| Падение записи: `could not load library ... plpgsql` | перезапустить Postgres (шаг 0) |
| Таблица пустая, сервер живой | проверить, что в БД есть непустые преподаватели: `SELECT * FROM teachers WHERE NOT is_deleted;` |
