package ru.kafpin.kafedraais.dao;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import ru.kafpin.kafedraais.models.Teacher;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;


public class TeacherDAO implements DAO<Teacher> {

    private static final String BASE_URL = "http://127.0.0.1:8080/v1/teachers";

    // HttpClient управляет соединениями
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final ObjectMapper mapper = new ObjectMapper();

    @Override
    public Teacher get(int id) {
        // Создаем запрос
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/" + id))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .GET()
                .build();
        try {
            // Отправляем запрос синхронно
            HttpResponse<String> response = client.send(request,
                    HttpResponse.BodyHandlers.ofString());
            // Проверяем код ответа
            if (response.statusCode() != 200) {
                throw new IOException("Ошибка! Получен код " + response.statusCode());
            }
            // Преобразуем JSON-ответ в объект сущности
            return mapper.readValue(response.body(), Teacher.class);
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось получить преподавателя (id=" + id + "): " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Запрос к серверу был прерван", e);
        }
    }

    @Override
    public List<Teacher> getAll() {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .GET()
                .build();
        try {
            HttpResponse<String> response = client.send(request,
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IOException("Ошибка! Получен код " + response.statusCode());
            }
            // TypeReference сохраняет информацию о типе объектов в списке
            return mapper.readValue(response.body(), new TypeReference<List<Teacher>>() {});
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось получить список преподавателей: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Запрос к серверу был прерван", e);
        }
    }

    /**
     * Получение списка преподавателей по параметру строки запроса:
     * GET /v1/teachers?sectionId=...
     */
    public List<Teacher> getAllBySection(int sectionId) {
        String query = BASE_URL + "?sectionId="
                + URLEncoder.encode(String.valueOf(sectionId), StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(query))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .GET()
                .build();
        try {
            HttpResponse<String> response = client.send(request,
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IOException("Ошибка! Получен код " + response.statusCode());
            }
            return mapper.readValue(response.body(), new TypeReference<List<Teacher>>() {});
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось получить список преподавателей кафедры " + sectionId + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Запрос к серверу был прерван", e);
        }
    }

    @Override
    public void save(Teacher teacher) {
        try {
            // Сериализуем объект сущности в JSON-строку
            String json = mapper.writeValueAsString(teacher);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = client.send(request,
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200 && response.statusCode() != 201) {
                throw new IOException("Ошибка! Получен код " + response.statusCode());
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось сохранить преподавателя: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Запрос к серверу был прерван", e);
        }
    }

    @Override
    public void update(Teacher teacher) {
        try {
            String json = mapper.writeValueAsString(teacher);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL + "/" + teacher.getId()))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = client.send(request,
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IOException("Ошибка! Получен код " + response.statusCode());
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось обновить преподавателя: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Запрос к серверу был прерван", e);
        }
    }

    @Override
    public void delete(int id) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/" + id))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .DELETE()
                .build();
        try {
            HttpResponse<String> response = client.send(request,
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200 && response.statusCode() != 204) {
                throw new IOException("Ошибка! Получен код " + response.statusCode());
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось удалить преподавателя: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Запрос к серверу был прерван", e);
        }
    }
}
