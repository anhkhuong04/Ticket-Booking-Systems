package com.lak.moviebooking.voucher.application;

import java.util.List;

public record VoucherSearchResult(List<VoucherAdminView> content, int page, int size,
        long totalElements, int totalPages) { }
