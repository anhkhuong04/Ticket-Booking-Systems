package com.lak.moviebooking.catalog.application;

import java.time.Instant;
import java.util.UUID;

public record CinemaArticle(
        UUID id, Category category, String title, String summary, String body, String coverUrl, String sourceUrl,
        Instant publishedAt, int version) {

    public enum Category { BLOG, REVIEW, NEWS }

    public record Summary(UUID id, Category category, String title, String summary, String coverUrl, Instant publishedAt) { }

    public record Write(Category category, String title, String summary, String body, String coverUrl, String sourceUrl, boolean published) { }
}
