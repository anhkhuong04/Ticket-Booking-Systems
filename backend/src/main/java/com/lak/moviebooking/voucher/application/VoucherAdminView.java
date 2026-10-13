package com.lak.moviebooking.voucher.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record VoucherAdminView(UUID id, String code, String discountType, long discountValue,
        long minOrderAmount, Long maxDiscountAmount, Instant startsAt, Instant endsAt,
        Integer usageLimit, int usageCount, Integer perUserLimit, String status,
        List<UUID> movieIds, List<UUID> cinemaIds, long version, boolean hasRedemptions,
        Instant createdAt, Instant updatedAt) { }
