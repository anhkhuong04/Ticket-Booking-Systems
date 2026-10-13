package com.lak.moviebooking.cinema.application;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
public interface CinemaReportingQuery {
    List<CinemaFact> batch(UUID only, Set<UUID> scope, boolean all, UUID after, boolean descending, int limit);
    List<UUID> auditoriumIds(UUID cinemaId, UUID after, int limit);
    Map<UUID, AuditoriumFact> auditoriums(Set<UUID> ids);
    record CinemaFact(UUID id, String name) { }
    record AuditoriumFact(UUID id, UUID cinemaId, String cinemaName) { }
}
