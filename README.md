# Лабораторная работа №7 — Получение JSON в приложениях

## Цель работы

Изучить способы работы с REST API из сторонних приложений: получить из JavaFX-приложения JSON-ответы сервера, преобразовать их в объекты сущностей с помощью Jackson и выполнить базовые CRUD-операции над единственной сущностью **Преподаватель** (тема курсовой работы — KafedraAIS).

## Архитектура проекта

Для лабы вместо прямого подключения JavaFX-клиента к PostgreSQL используется прослойка — HTTP-сервер, отдающий JSON по адресам вида `/v1/teachers`. Стиль адресов и методов взяты из методички (GET/POST/PUT/DELETE), но реализовано всё без REST-фреймворков (Spring и т.п.) — только стандартные средства JDK и Jackson.

```
JavaFX-клиент (kafedra-client)  --HTTP/JSON-->  HTTP-сервер (kafedra-server)  --JDBC-->  PostgreSQL (kafedra_db)
```

- **kafedra-client** — JavaFX-приложение из курсовой работы. Изменён только один слой: `TeacherDAO` вместо JDBC (`PreparedStatement`/хранимые процедуры) теперь ходит на сервер через стандартный JDK HTTP-клиент `java.net.http.HttpClient` (Java 11+) и Jackson. Никаких REST-клиентов (RestTemplate, WebClient и т.п.) — работаем в JavaFX средствами JDK. Остальные DAO не тронуты. Интерфейс `DAO<T>` не менялся, поэтому контроллеры остались без изменений.
- **kafedra-server** — сервер на встроенном в JDK `com.sun.net.httpserver.HttpServer` (без Spring и прочих REST-фреймворков): `TeacherHttpServer` поднимает сервер на порту 8080, `TeacherHandler` разбирает запросы по методам и путям, читает данные из таблицы `Teachers` через JDBC (как в курсовой) и отдаёт JSON через Jackson.
- **Стек:** Java 21, JavaFX 21, Jackson 2.16, `com.sun.net.httpserver` (JDK), JDBC, PostgreSQL.

## API сервера

| Метод | URL | Назначение |
|---|---|---|
| GET | `/v1/teachers` | список всех преподавателей |
| GET | `/v1/teachers?sectionId=...` | список преподавателей по кафедре (параметр строки запроса) |
| GET | `/v1/teachers/{id}` | преподаватель по ID |
| POST | `/v1/teachers` | создание нового преподавателя (тело — JSON) |
| PUT | `/v1/teachers/{id}` | изменение выбранного преподавателя |
| DELETE | `/v1/teachers/{id}` | удаление преподавателя |

## Как устроен клиентский DAO

Последовательность в каждом методе `TeacherDAO` (по методичке):

1. Конструируется `HttpRequest` (URI, таймаут, заголовок `Accept: application/json`, для POST/PUT — `Content-Type: application/json`).
2. Запрос отправляется **синхронно**: `client.send(request, HttpResponse.BodyHandlers.ofString())` — асинхронный подход в JavaFX в этой работе не используется.
3. Проверяется код ответа (`200`/`201`/`204`), иначе ошибка логируется.
4. JSON из `response.body()` преобразуется Jackson:
   - объект → `mapper.readValue(body, Teacher.class)`;
   - список → `mapper.readValue(body, new TypeReference<List<Teacher>>() {})` — `TypeReference` сохраняет информацию о типе элементов списка;
   - при отправке сущность сериализуется в строку: `mapper.writeValueAsString(teacher)`.

Список преподавателей отображается в `TableView` (вкладки «Преподаватели»), добавление/редактирование/удаление — кнопками на той же вкладке.

## Запуск

1. Поднять PostgreSQL с базой `kafedra_db` (та же, что в курсовой).
2. Запустить сервер:
   ```bash
   cd kafedra-server
   ./mvnw compile exec:java
   ```
3. Запустить клиент:
   ```bash
   cd kafedra-client
   ./mvnw javafx:run
   ```

## Проверка сервера без клиента

```bash
curl http://127.0.0.1:8080/v1/teachers
curl http://127.0.0.1:8080/v1/teachers/1
curl -X POST http://127.0.0.1:8080/v1/teachers \
  -H "Content-Type: application/json" \
  -d '{"fullName":"Тестов Тест Тестович","position":"Доцент","academicDegree":"Кандидат наук","email":"test@example.com"}'
curl -X PUT http://127.0.0.1:8080/v1/teachers/1 \
  -H "Content-Type: application/json" \
  -d '{"fullName":"Обновлённый ФИО","position":"Профессор"}'
curl -X DELETE http://127.0.0.1:8080/v1/teachers/1
```
