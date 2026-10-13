package com.lak.moviebooking.reporting.application;
import java.util.List;
import java.util.UUID;
public record ReportMovieOptions(List<Movie> content, int page, int size, long totalElements, int totalPages) {
    public record Movie(UUID id, String title) { }
}
