package com.lak.moviebooking.showtime.application;
import java.time.Instant;
import java.util.UUID;
public interface ShowtimeBookingQuery {
    Context find(UUID showtimeId);
    record Context(UUID movieId, UUID auditoriumId, String status, Instant salesCloseAt, Instant startAt) { }
}
