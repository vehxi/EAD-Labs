package ru.kafpin.kafedraserver;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Обработчик запросов к /v1/teachers.
 * <p>
 * GET    /v1/teachers            - список всех преподавателей
 * GET    /v1/teachers?sectionId= - список преподавателей по кафедре (параметр строки запроса)
 * GET    /v1/teachers/{id}       - преподаватель по ID
 * POST   /v1/teachers            - создание нового преподавателя (тело — JSON)
 * PUT    /v1/teachers/{id}       - изменение преподавателя
 * DELETE /v1/teachers/{id}       - удаление преподавателя
 * <p>
 * Данные читаются из таблицы Teachers через JDBC, ответ отдаётся
 * в формате JSON (библиотека Jackson).
 */
public class TeacherHandler implements HttpHandler {

    private final ObjectMapper mapper = new ObjectMapper();

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        String query = exchange.getRequestURI().getQuery();

        try {
            switch (method) {
                case "GET" -> handleGet(exchange, path, query);
                case "POST" -> handlePost(exchange);
                case "PUT" -> handlePut(exchange, path);
                case "DELETE" -> handleDelete(exchange, path);
                default -> sendResponse(exchange, 405, "{\"error\":\"Метод не поддерживается\"}");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            sendResponse(exchange, 500, "{\"error\":\"Ошибка базы данных\"}");
        }
    }

    // --- GET: объект по ID, список или список по параметру ---
    private void handleGet(HttpExchange exchange, String path, String query) throws SQLException, IOException {
        Integer id = extractId(path);
        if (id != null) {
            Teacher teacher = findById(id);
            if (teacher == null) {
                sendResponse(exchange, 404, "{\"error\":\"Преподаватель не найден\"}");
            } else {
                sendResponse(exchange, 200, mapper.writeValueAsString(teacher));
            }
            return;
        }

        Integer sectionId = extractSectionId(query);
        List<Teacher> teachers;
        if (sectionId != null) {
            teachers = findList(BASE_SELECT + " AND SectionID = ? ORDER BY TeacherID",
                    ps -> ps.setInt(1, sectionId));
        } else {
            teachers = findList(BASE_SELECT + " ORDER BY TeacherID", ps -> {});
        }
        sendResponse(exchange, 200, mapper.writeValueAsString(teachers));
    }

    // --- POST: создание нового преподавателя из JSON в теле запроса ---
    private void handlePost(HttpExchange exchange) throws SQLException, IOException {
        String body = readBody(exchange);
        Teacher teacher;
        try {
            teacher = mapper.readValue(body, Teacher.class);
        } catch (IOException e) {
            sendResponse(exchange, 400, "{\"error\":\"Некорректный JSON\"}");
            return;
        }

        // В БД ФИО хранится раздельно (lastname/firstname/patronymic),
        // поэтому разбиваем полученное fullName по словам.
        String[] nameParts = splitFullName(teacher.getFullName());
        String sql = "INSERT INTO Teachers (Lastname, Firstname, Patronymic, Position, AcademicDegree, " +
                "ScientificInterests, ConsultationSchedule, Photo, Email, SectionID) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING TeacherID";
        try (PreparedStatement ps = DatabaseHandler.getConnection().prepareStatement(sql)) {
            ps.setString(1, nameParts[0]);
            ps.setString(2, nameParts[1]);
            ps.setString(3, nameParts[2]);
            fillRest(ps, teacher, 4);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    teacher.setId(rs.getInt("TeacherID"));
                }
            }
        }
        sendResponse(exchange, 201, mapper.writeValueAsString(teacher));
    }

    // --- PUT: изменение преподавателя ---
    private void handlePut(HttpExchange exchange, String path) throws SQLException, IOException {
        Integer id = extractId(path);
        if (id == null) {
            sendResponse(exchange, 400, "{\"error\":\"Не указан идентификатор\"}");
            return;
        }
        String body = readBody(exchange);
        Teacher teacher;
        try {
            teacher = mapper.readValue(body, Teacher.class);
        } catch (IOException e) {
            sendResponse(exchange, 400, "{\"error\":\"Некорректный JSON\"}");
            return;
        }

        String[] nameParts = splitFullName(teacher.getFullName());
        String sql = "UPDATE Teachers SET Lastname = ?, Firstname = ?, Patronymic = ?, Position = ?, " +
                "AcademicDegree = ?, ScientificInterests = ?, ConsultationSchedule = ?, Photo = ?, " +
                "Email = ?, SectionID = ? " +
                "WHERE TeacherID = ? AND NOT COALESCE(is_deleted, FALSE)";
        try (PreparedStatement ps = DatabaseHandler.getConnection().prepareStatement(sql)) {
            ps.setString(1, nameParts[0]);
            ps.setString(2, nameParts[1]);
            ps.setString(3, nameParts[2]);
            fillRest(ps, teacher, 4);
            ps.setInt(11, id);
            int updated = ps.executeUpdate();
            if (updated == 0) {
                sendResponse(exchange, 404, "{\"error\":\"Преподаватель не найден\"}");
                return;
            }
        }
        teacher.setId(id);
        sendResponse(exchange, 200, mapper.writeValueAsString(teacher));
    }

    // --- DELETE: удаление преподавателя ---
    private void handleDelete(HttpExchange exchange, String path) throws SQLException, IOException {
        Integer id = extractId(path);
        if (id == null) {
            sendResponse(exchange, 400, "{\"error\":\"Не указан идентификатор\"}");
            return;
        }
        // Мягкое удаление — как в курсовой работе (процедура delete_teacher
        // помечает запись is_deleted = TRUE, а не удаляет строку).
        try (PreparedStatement ps = DatabaseHandler.getConnection()
                .prepareStatement("UPDATE Teachers SET is_deleted = TRUE " +
                        "WHERE TeacherID = ? AND NOT COALESCE(is_deleted, FALSE)")) {
            ps.setInt(1, id);
            int deleted = ps.executeUpdate();
            if (deleted == 0) {
                sendResponse(exchange, 404, "{\"error\":\"Преподаватель не найден\"}");
                return;
            }
        }
        sendResponse(exchange, 204, "");
    }

    // --- Вспомогательные методы ---

    private interface QuerySetter {
        void apply(PreparedStatement ps) throws SQLException;
    }

    // ФИО в БД хранится в трёх колонках, собираем fullName на стороне сервера.
    // is_deleted — признак мягкого удаления из курсовой работы.
    private static final String BASE_SELECT =
            "SELECT TeacherID, " +
            "trim(concat_ws(' ', NULLIF(Lastname, ''), NULLIF(Firstname, ''), NULLIF(Patronymic, ''))) AS FullName, " +
            "Position, AcademicDegree, ScientificInterests, ConsultationSchedule, Photo, Email, SectionID " +
            "FROM Teachers WHERE NOT COALESCE(is_deleted, FALSE)";

    private Teacher findById(int id) throws SQLException {
        List<Teacher> list = findList(BASE_SELECT + " AND TeacherID = ?",
                ps -> ps.setInt(1, id));
        return list.isEmpty() ? null : list.get(0);
    }

    private List<Teacher> findList(String sql, QuerySetter setter) throws SQLException {
        List<Teacher> teachers = new ArrayList<>();
        try (PreparedStatement ps = DatabaseHandler.getConnection().prepareStatement(sql)) {
            setter.apply(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    teachers.add(mapRow(rs));
                }
            }
        }
        return teachers;
    }

    private Teacher mapRow(ResultSet rs) throws SQLException {
        Teacher teacher = new Teacher();
        teacher.setId(rs.getInt("TeacherID"));
        teacher.setFullName(rs.getString("FullName"));
        teacher.setPosition(rs.getString("Position"));
        teacher.setAcademicDegree(rs.getString("AcademicDegree"));
        teacher.setScientificInterests(rs.getString("ScientificInterests"));
        teacher.setConsultationSchedule(rs.getString("ConsultationSchedule"));
        teacher.setPhoto(rs.getBytes("Photo"));
        teacher.setEmail(rs.getString("Email"));
        int sectionId = rs.getInt("SectionID");
        if (!rs.wasNull()) {
            teacher.setSectionId(sectionId);
        }
        return teacher;
    }

    // Остальные поля после трёх частей ФИО
    private void fillRest(PreparedStatement ps, Teacher teacher, int start) throws SQLException {
        ps.setString(start, teacher.getPosition());
        ps.setString(start + 1, teacher.getAcademicDegree());
        ps.setString(start + 2, teacher.getScientificInterests());
        ps.setString(start + 3, teacher.getConsultationSchedule());
        ps.setBytes(start + 4, teacher.getPhoto());
        ps.setString(start + 5, teacher.getEmail());
        if (teacher.getSectionId() != null) {
            ps.setInt(start + 6, teacher.getSectionId());
        } else {
            ps.setNull(start + 6, Types.INTEGER);
        }
    }

    /** Разбивает "Фамилия Имя Отчество" на три части (недостающие — пустые). */
    private String[] splitFullName(String fullName) {
        String[] parts = (fullName == null ? "" : fullName.trim()).split("\\s+");
        return new String[]{
                parts.length > 0 ? parts[0] : "",
                parts.length > 1 ? parts[1] : "",
                parts.length > 2 ? parts[2] : ""
        };
    }

    /** Возвращает {id} из пути /v1/teachers/{id}, либо null. */
    private Integer extractId(String path) {
        String prefix = "/v1/teachers/";
        if (!path.startsWith(prefix)) {
            return null;
        }
        try {
            return Integer.parseInt(path.substring(prefix.length()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Возвращает значение параметра sectionId из строки запроса, либо null. */
    private Integer extractSectionId(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        for (String param : query.split("&")) {
            String[] pair = param.split("=", 2);
            if (pair.length == 2 && pair[0].equals("sectionId")) {
                try {
                    return Integer.parseInt(pair[1]);
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }
        return null;
    }

    private String readBody(HttpExchange exchange) throws IOException {
        return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private void sendResponse(HttpExchange exchange, int code, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        if (code == 204) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }
        exchange.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
