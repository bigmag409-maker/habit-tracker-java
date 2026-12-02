package ru.habittracker;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class App {
    private static final Gson JSON = new Gson();
    private static final List<Habit> habits = new ArrayList<>();

    record Habit(UUID id, String title) {}
    record NewHabit(String title) {}

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", App::handle);
        server.start();
        System.out.println("HABITS API listening on " + port);
    }

    private static void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();
        try (exchange) {
            System.out.println(method + " " + path);
            if (path.equals("/") || path.equals("/health")) {
                send(exchange, 200, Map.of("service", "habits", "status", "ok"));
            } else if (path.equals("/api/habits") && method.equals("GET")) {
                send(exchange, 200, habits);
            } else if (path.equals("/api/habits") && method.equals("POST")) {
                try {
                    var input = JSON.fromJson(new String(exchange.getRequestBody().readNBytes(4096), StandardCharsets.UTF_8), NewHabit.class);
                    if (input == null || input.title() == null || input.title().isBlank() || input.title().strip().length() > 80) {
                        send(exchange, 400, Map.of("error", "Введите название до 80 символов"));
                        return;
                    }
                    var habit = new Habit(UUID.randomUUID(), input.title().strip());
                    habits.add(habit);
                    send(exchange, 201, habit);
                } catch (JsonParseException invalid) {
                    send(exchange, 400, Map.of("error", "Некорректный JSON"));
                }
            } else {
                send(exchange, 404, Map.of("error", "Маршрут не найден"));
            }
        }
    }

    private static void send(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = JSON.toJson(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
