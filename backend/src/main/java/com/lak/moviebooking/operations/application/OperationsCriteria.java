package com.lak.moviebooking.operations.application;

import java.time.LocalDate;
import java.util.UUID;

public record OperationsCriteria(String query, String status, String exception, UUID cinemaId,
                                 LocalDate date, boolean overdue, String role, int page, int size) {
    public OperationsCriteria {
        if (page < 0 || page > 1_000_000 || size < 1 || size > 100 || (query != null && query.length() > 150)) {
            throw new IllegalArgumentException("Invalid operation search criteria");
        }
    }
}
