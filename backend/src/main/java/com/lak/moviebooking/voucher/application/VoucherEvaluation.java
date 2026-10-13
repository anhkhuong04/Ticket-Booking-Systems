package com.lak.moviebooking.voucher.application;
import java.util.UUID;
public record VoucherEvaluation(UUID voucherId, String voucherCode, long discountAmount) { }
