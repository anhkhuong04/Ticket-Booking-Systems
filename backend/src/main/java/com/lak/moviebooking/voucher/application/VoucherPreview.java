package com.lak.moviebooking.voucher.application;
import java.util.UUID;
public interface VoucherPreview {
    VoucherEvaluation preview(UUID userId, String code, VoucherEligibilityContext context);
}
