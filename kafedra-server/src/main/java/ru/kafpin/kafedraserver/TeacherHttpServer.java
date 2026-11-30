package ru.kafpin.kafedraserver;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/**
 * Точка входа HTTP-сервера (ЛР7).
 * Используется стандартный встроенный в JDK сервер com.sun.net.httpserver.HttpServer —
 * никаких Spring/REST-фреймворков, тот же JDK, что и у JavaFX-клиента.
 */
public class TeacherHttpServer {

    private static final int PORT = 8080;

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", PORT), 0);
        server.createContext("/v1/teachers", new TeacherHandler());
        server.setExecutor(Executors.newFixedThreadPool(10));
        server.start();
        System.out.println("HTTP сервер запущен: http://127.0.0.1:" + PORT + "/v1/teachers");
    }
}
