package com.lak.moviebooking.reporting.application;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

public interface ReportingQuery {
    ReportBreakdown breakdown(ReportingCriteria criteria, Set<UUID> cinemaScope, boolean allCinemas);
    VoucherReport vouchers(ReportingCriteria criteria, Set<UUID> cinemaScope, boolean allCinemas);
    ReportMovieOptions movies(UUID cinemaId, String query, int page, int size, Set<UUID> cinemaScope, boolean allCinemas);
    ReportSummary summary(LocalDate from, LocalDate to, UUID cinemaId, Set<UUID> cinemaScope,
                          boolean allCinemas);
}
