package com.lak.moviebooking.catalog.application;

import java.time.Instant;
import java.util.UUID;

public record HomeBanner(UUID id, UUID movieId, String movieTitle, String ageRating, int durationMinutes,
        String imageUrl, String mediaType, String trailerUrl, String status, int sortOrder,
        Instant startsAt, Instant endsAt, int version) {
}
