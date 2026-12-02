package ru.habittracker;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class App {
    private static final Gson JSON = new Gson();
    private static String password;

    record Habit(UUID id, String title) {}
    record NewHabit(String title) {}

    public static void main(String[] args) throws IOException, SQLException {
        password = Files.readString(Path.of(System.getenv("POSTGRES_PASSWORD_FILE"))).strip();
        try (var db = connect(); var sql = db.createStatement()) {
            sql.execute("CREATE TABLE IF NOT EXISTS habits (id uuid PRIMARY KEY, title varchar(80) NOT NULL)");
        }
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
                try (var db = connect(); var sql = db.createStatement(); var rows = sql.executeQuery("SELECT id, title FROM habits ORDER BY title")) {
                    List<Habit> habits = new ArrayList<>();
                    while (rows.next()) {
                        habits.add(new Habit(rows.getObject(1, UUID.class), rows.getString(2)));
                    }
                    send(exchange, 200, habits);
                } catch (SQLException failure) {
                    databaseError(exchange, failure);
                }
            } else if (path.equals("/api/habits") && method.equals("POST")) {
                try {
                    var input = JSON.fromJson(new String(exchange.getRequestBody().readNBytes(4096), StandardCharsets.UTF_8), NewHabit.class);
                    if (input == null || input.title() == null || input.title().isBlank() || input.title().strip().length() > 80) {
                        send(exchange, 400, Map.of("error", "Введите название до 80 символов"));
                        return;
                    }
                    var habit = new Habit(UUID.randomUUID(), input.title().strip());
                    try (var db = connect(); var insert = db.prepareStatement("INSERT INTO habits (id, title) VALUES (?, ?)")) {
                        insert.setObject(1, habit.id());
                        insert.setString(2, habit.title());
                        insert.executeUpdate();
                    }
                    send(exchange, 201, habit);
                } catch (JsonParseException invalid) {
                    send(exchange, 400, Map.of("error", "Некорректный JSON"));
                } catch (SQLException failure) {
                    databaseError(exchange, failure);
                }
            } else {
                send(exchange, 404, Map.of("error", "Маршрут не найден"));
            }
        }
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(System.getenv("JDBC_URL"), System.getenv("POSTGRES_USER"), password);
    }

    private static void databaseError(HttpExchange exchange, SQLException failure) throws IOException {
        System.err.println("PostgreSQL: " + failure.getSQLState());
        send(exchange, 503, Map.of("error", "База данных недоступна"));
    }

    private static void send(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = JSON.toJson(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
