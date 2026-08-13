package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;

import java.util.*;
import java.util.stream.Collectors;

public class MoviesStore {

    private final Map<Integer, Movie> movies = new HashMap<>();
    private int id = 1;

    public List<Movie> getAllMovies() {
        List<Movie> movieList = new ArrayList<>();
        for (Movie movie : movies.values()) {
            movieList.add(movie);
        }
        return movieList;
    }

    public Movie addMovie(Movie movie) {
        movie.setId(id);
        movies.put(id, movie);
        id++;
        return movie;
    }

    public Optional<Movie> getMovieById(int id) {
        if (movies.containsKey(id)) {
            return Optional.of(movies.get(id));
        } else {
            return Optional.empty();
        }
    }

    public boolean deleteMovie(int id) {
        return movies.remove(id) != null;
    }

    public List<Movie> findByYear(int year) {
        return movies.values().stream()
                .filter(movie -> movie.getYear() == year)
                .collect(Collectors.toList());
    }

    public void clear() {
        movies.clear();
        id = 1;
    }
}