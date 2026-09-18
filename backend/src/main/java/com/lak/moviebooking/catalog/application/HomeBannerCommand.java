package com.lak.moviebooking.catalog.application;

import java.time.Instant;
import java.util.UUID;

public record HomeBannerCommand(UUID movieId, String imageUrl, String mediaType, String status,
        int sortOrder, Instant startsAt, Instant endsAt) {
}
