package com.lak.moviebooking.showtime.application;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
public interface ShowtimeReportingQuery {
    List<ShowtimeFact> batch(UUID movieId, Set<UUID> auditoriumIds, UUID after, boolean descending, int limit, Instant from, Instant to);
    List<ShowtimeFact> find(Set<UUID> ids, Instant from, Instant to);
    record ShowtimeFact(UUID id, UUID movieId, UUID auditoriumId, Instant startAt, String status, long sold, long capacity) { }
}
