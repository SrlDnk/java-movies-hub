package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import org.junit.jupiter.api.*;

import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class MoviesApiTest {
    private static final String BASE = "http://localhost:8080";
    private static final Gson gson = new Gson();
    private static MoviesServer server;
    private static HttpClient client;
    private static MoviesStore store;

    @BeforeAll
    static void beforeAll() {
        store = new MoviesStore();
        server = new MoviesServer(store, 8080);
        server.start();
        client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    }

    @BeforeEach
    void beforeEach() {
        store.clear();
    }

    @AfterAll
    static void afterAll() {
        server.stop();
    }

    @DisplayName("GET /movies при пустом хранилище возвращает пустой массив")
    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .GET()
                .build();
        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(200, response.statusCode(), "GET /movies должен вернуть 200");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        String body = response.body().trim();
        assertTrue(body.startsWith("[") && body.endsWith("]"), "Ожидается JSON-массив");
    }

    @DisplayName("GET /movies возвращает список ранее добавленных фильмов")
    @Test
    void getMovies_whenHasMovies_returnsMoviesArray() throws Exception {
        store.addMovie(new Movie("Зелёная миля", 1999));
        store.addMovie(new Movie("Начало", 2010));
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .GET()
                .build();
        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(200, response.statusCode(), "GET /movies должен вернуть 200");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        List<Movie> movies = gson.fromJson(response.body(), new ListOfMoviesTypeToken().getType());

        assertEquals(2, movies.size(), "Список должен равняться двум");
        assertEquals("Зелёная миля", movies.get(0).getTitle(), "Название должно совпадать");
        assertEquals("Начало", movies.get(1).getTitle(), "Название должно совпадать");
    }

    @DisplayName("POST /movies с корректными данными создаёт фильм и возвращает 201")
    @Test
    void postMovies_whenValidData_201() throws Exception {
        String requestBody = "{\"title\":\"Интерстеллар\",\"year\":2014}";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();
        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(201, response.statusCode(), "POST /movies должен вернуть 201");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        Movie postMovie = gson.fromJson(response.body(), Movie.class);

        assertEquals("Интерстеллар", postMovie.getTitle(), "Название должно совпадать");
        assertEquals(2014, postMovie.getYear(), "Год фильма должен совпадать");
        assertTrue(postMovie.getId() > 0, "Фильму должен быть присвоен id");
    }

    @DisplayName("POST /movies с пустым названием возвращает 422")
    @Test
    void postMovies_whenEmptyTitle_Return422() throws Exception {
        String requestBody = "{\"title\":\"\",\"year\":2007}";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();
        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(422, response.statusCode(), "POST /movies должен вернуть 422");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);

        assertNotNull(error.getError(), "Ответ должен содержать поле ошибки");
        assertNotNull(error.getDetails(), "Ответ должен содержать детали ошибки");
        assertFalse(error.getDetails().isEmpty(), "Детали не должны быть пустыми");
    }

    @DisplayName("POST /movies с названием длиннее 100 символов возвращает 422")
    @Test
    void postMovies_whenLongTitleMoreThan100_Return422() throws Exception {
        String longTitle = "a".repeat(101);
        String requestBody = "{\"title\":\"" + longTitle + "\",\"year\":2007}";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();
        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(422, response.statusCode(), "POST /movies должен вернуть 422");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);

        assertNotNull(error.getError(), "Ответ должен содержать поле ошибки");
        assertNotNull(error.getDetails(), "Ответ должен содержать детали ошибки");
        assertFalse(error.getDetails().isEmpty(), "Детали не должны быть пустыми");
    }

    @DisplayName("POST /movies с годом вне диапазона между 1888 и текущим годом+1 возвращает 422")
    @Test
    void postMovies_whenInvalidYear_Return422() throws Exception {
        String requestBody = "{\"title\":\"ПервоеКино\",\"year\":1886}";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();
        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(422, response.statusCode(), "POST /movies должен вернуть 422");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);

        assertNotNull(error.getError(), "Ответ должен содержать поле ошибки");
        assertNotNull(error.getDetails(), "Ответ должен содержать детали ошибки");
        assertFalse(error.getDetails().isEmpty(), "Детали не должны быть пустыми");
    }

    @DisplayName("POST /movies с Content-Type text/plain возвращает 415")
    @Test
    void postMovies_whenWrongContentType_Return415() throws Exception {
        String requestBody = "{\"title\":\"Аватар\",\"year\":2009}";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();
        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(415, response.statusCode(), "POST /movies должен вернуть 415");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);

        assertNotNull(error.getError(), "Ответ должен содержать поле ошибки");
    }

    @DisplayName("POST /movies с некорректным JSON возвращает 400")
    @Test
    void postMovies_whenInvalidJson_Return400() throws Exception {
        String requestBody = "{\"title\":\"Аватар\"";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();
        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(400, response.statusCode(), "POST /movies должен вернуть 400");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);

        assertNotNull(error.getError(), "Ответ должен содержать поле ошибки");
    }

    @DisplayName("GET /movies/{id} возвращает фильм по существующему id")
    @Test
    void getMovieById_whenExists_Return200() throws Exception {
        Movie movie = new Movie("Аватар", 2009);
        store.addMovie(movie);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/" + movie.getId()))
                .GET()
                .build();

        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(200, response.statusCode(), "GET /movies/{id} должен вернуть 200");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        Movie getMovie = gson.fromJson(response.body(), Movie.class);

        assertEquals(movie.getId(), getMovie.getId(), "Id фильма должно совпадать");
        assertEquals("Аватар", getMovie.getTitle(), "Название должно совпадать");
        assertEquals(2009, getMovie.getYear(), "Год выпуска должен совпадать");
    }

    @DisplayName("GET /movies/{id} с несуществующим id возвращает 404")
    @Test
    void getMovieById_whenNotFound_Return404() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/999"))
                .GET()
                .build();

        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(404, response.statusCode(), "GET /movies/{id} должен вернуть 404");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);

        assertNotNull(error.getError(), "Ответ должен содержать поле ошибки");
    }

    @DisplayName("GET /movies/{id} с нечисловым id возвращает 400")
    @Test
    void getMovieById_whenInvalidId_Return400() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/abc"))
                .GET()
                .build();

        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(400, response.statusCode(), "GET /movies/{id} должен вернуть 400");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);

        assertNotNull(error.getError(), "Ответ должен содержать поле ошибки");
    }

    @DisplayName("DELETE /movies/{id} удаляет фильм и возвращает 204 без тела")
    @Test
    void deleteMovie_whenExists_Return204() throws Exception {
        Movie movie = new Movie("Аватар", 2009);
        store.addMovie(movie);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/" + movie.getId()))
                .DELETE()
                .build();

        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(204, response.statusCode(), "DELETE /movies/{id} должен вернуть 204");

        assertTrue(response.body().isEmpty(), "Тело ответа должно быть пустым");
        assertTrue(store.getMovieById(movie.getId()).isEmpty(), "Фильм должен быть удалён");
    }

    @DisplayName("DELETE /movies/{id} с несуществующим id возвращает 404")
    @Test
    void deleteMovie_whenNotFound_Return404() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/999"))
                .DELETE()
                .build();

        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(404, response.statusCode(), "DELETE /movies/{id} должен вернуть 404");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);

        assertNotNull(error.getError(), "Ответ должен содержать поле ошибки");
    }

    @DisplayName("DELETE /movies/{id} с нечисловым id возвращает 400")
    @Test
    void deleteMovie_whenInvalidId_Return400() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/abc"))
                .DELETE()
                .build();

        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(400, response.statusCode(), "DELETE /movies/{id} должен вернуть 400");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);

        assertNotNull(error.getError(), "Ответ должен содержать поле ошибки");
    }

    @DisplayName("GET /movies?year=YYYY возвращает фильмы указанного года")
    @Test
    void getMovies_whenYearFilter_Return200() throws Exception {
        store.addMovie(new Movie("Плохие парни 2", 2003));
        store.addMovie(new Movie("Брюс Всемогущий", 2003));
        store.addMovie(new Movie("Форрест Гамп", 1994));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=2003"))
                .GET()
                .build();
        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(200, response.statusCode(), "GET /movies?year=YYYY должен вернуть 200");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        List<Movie> movies = gson.fromJson(response.body(), new ListOfMoviesTypeToken().getType());
        assertEquals(2, movies.size(), "Список должен равняться двум");
        assertEquals("Плохие парни 2", movies.get(0).getTitle(),
                "Название должно совпадать");
        assertEquals("Брюс Всемогущий", movies.get(1).getTitle(), "Название должно совпадать");
    }

    @DisplayName("GET /movies?year=YYYY возвращает пустой список, если совпадений нет")
    @Test
    void getMovies_whenYearFilterNoMatches_Return200() throws Exception {
        store.addMovie(new Movie("Форрест Гамп", 1994));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=2003"))
                .GET()
                .build();
        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(200, response.statusCode(), "GET /movies?year=YYYY должен вернуть 200");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        List<Movie> movies = gson.fromJson(response.body(), new ListOfMoviesTypeToken().getType());
        assertTrue(movies.isEmpty(), "Должно быть пусто из-за отсутствия фильмов 2003 года");
    }

    @DisplayName("GET /movies?year=YYYY с нечисловым параметром возвращает 400")
    @Test
    void getMovies_whenInvalidYearParam_Return400() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=aaa"))
                .GET()
                .build();
        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(400, response.statusCode(), "GET /movies?year=YYYY должен вернуть 400");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);

        assertNotNull(error.getError(), "Ответ должен содержать поле ошибки");
    }

    @DisplayName("Неподдерживаемый HTTP-метод возвращает 405")
    @Test
    void movies_whenUnsupportedMethod_Return405() throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .method("PUT", HttpRequest.BodyPublishers.noBody())
                .build();

        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);
        HttpResponse<String> response = client.send(request, responseBodyHandler);

        assertEquals(405, response.statusCode(), "Должено вернуть код ошибки 405");

        String contentTypeHeaderValue = response.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue, "Content-Type должен содержать формат данных и кодировку");

        ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);

        assertNotNull(error.getError(), "Ответ должен содержать поле ошибки");
    }
}