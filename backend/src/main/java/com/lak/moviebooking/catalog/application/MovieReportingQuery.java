package com.lak.moviebooking.catalog.application;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
public interface MovieReportingQuery {
    List<MovieFact> batch(UUID only, UUID after, boolean descending, int limit);
    Map<UUID, String> titles(Set<UUID> ids);
    record MovieFact(UUID id, String title) { }
}
