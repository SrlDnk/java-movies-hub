package ru.practicum.moviehub.http;

import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MoviesHandler extends BaseHttpHandler {
    private final MoviesStore store;
    private static final int TITLE_MAX_LENGTH = 100;
    private static final int YEAR_START = 1888;
    private static final int YEAR_END = Year.now().getValue() + 1;

    public MoviesHandler(MoviesStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        if (path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        String[] parts = path.split("/");
        switch (method.toUpperCase()) {
            case "GET":
                if (parts.length == 2) {
                    handleGetAll(exchange);
                    break;
                } else if (parts.length == 3) {
                    handleById(exchange, parts[2]);
                    break;
                } else {
                    sendError(exchange, 404, "Эндпоинт не найден");
                    break;
                }

            case "POST":
                handlePost(exchange);
                break;
            case "DELETE":
                if (parts.length == 3) {
                    handleDelete(exchange, parts[2]);
                    break;
                } else {
                    sendError(exchange, 404, "Эндпоинт не найден");
                    break;
                }
            default:
                sendError(exchange, 405, "Метод не поддерживается");
        }
    }

    private void handleGetAll(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getQuery();
        if (query == null) {
            sendJson(exchange, 200, gson.toJson(store.getAllMovies()));
            return;
        }
        if (query.startsWith("year=")) {
            String yearValue = URLDecoder.decode(query.substring(5), StandardCharsets.UTF_8).trim();
            int year;
            try {
                year = Integer.parseInt(yearValue);
            } catch (NumberFormatException e) {
                sendError(exchange, 400, "Некорректный параметр запроса — 'year'");
                return;
            }
            sendJson(exchange, 200, gson.toJson(store.findByYear(year)));
        } else {
            sendError(exchange, 400, "Некорректный параметр запроса — 'year'");
        }
    }

    private void handleById(HttpExchange exchange, String strId) throws IOException {
        int id;
        try {
            id = Integer.parseInt(strId);
        } catch (NumberFormatException e) {
            sendError(exchange, 400, "Некорректный ID");
            return;
        }
        Optional<Movie> movie = store.getMovieById(id);
        if (movie.isEmpty()) {
            sendError(exchange, 404, "Фильм не найден");
        } else {
            sendJson(exchange, 200, gson.toJson(movie.get()));
        }
    }

    private void handleDelete(HttpExchange exchange, String strId) throws IOException {
        int id;
        try {
            id = Integer.parseInt(strId);
        } catch (NumberFormatException e) {
            sendError(exchange, 400, "Некорректный ID");
            return;
        }
        if (store.deleteMovie(id)) {
            sendNoContent(exchange);
        } else {
            sendError(exchange, 404, "Фильм не найден");
        }
    }

    private void handlePost(HttpExchange exchange) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.toLowerCase().startsWith("application/json")) {
            sendError(exchange, 415, "Ожидается Content-Type: application/json");
            return;
        }
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Movie movie;
        try {
            movie = gson.fromJson(body, Movie.class);
        } catch (JsonSyntaxException e) {
            sendError(exchange, 400, "Некорректный JSON файл в теле запроса");
            return;
        }
        List<String> errors = validate(movie);
        if (!errors.isEmpty()) {
            ErrorResponse error = new ErrorResponse("Ошибка валидации", errors);
            sendJson(exchange, 422, gson.toJson(error));
            return;
        }
        Movie createdMovie = store.addMovie(movie);
        sendJson(exchange, 201, gson.toJson(createdMovie));
    }

    private List<String> validate(Movie movie) {
        List<String> errors = new ArrayList<>();
        if (movie.getTitle() == null || movie.getTitle().isBlank()) {
            errors.add("Название фильма не добавлено");
        } else if (movie.getTitle().length() > TITLE_MAX_LENGTH) {
            errors.add("Название фильма больше " + TITLE_MAX_LENGTH + " символов");
        }
        if (movie.getYear() < YEAR_START || movie.getYear() > YEAR_END) {
            errors.add("Год выпуска фильма должен быть в диапазоне между " + YEAR_START + " и " + YEAR_END);
        }
        return errors;
    }
}
