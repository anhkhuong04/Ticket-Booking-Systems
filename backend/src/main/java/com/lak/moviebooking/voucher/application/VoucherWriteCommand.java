package com.lak.moviebooking.voucher.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record VoucherWriteCommand(String code, String discountType, long discountValue,
        long minOrderAmount, Long maxDiscountAmount, Instant startsAt, Instant endsAt,
        Integer usageLimit, Integer perUserLimit, String status, List<UUID> movieIds,
        List<UUID> cinemaIds, Long version) { }
