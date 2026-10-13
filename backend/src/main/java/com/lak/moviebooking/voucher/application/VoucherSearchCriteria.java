package com.lak.moviebooking.voucher.application;

import java.time.LocalDate;

public record VoucherSearchCriteria(String query, String status, LocalDate from,
        LocalDate to, int page, int size, String sort) { }
