package com.lak.moviebooking.voucher.domain;

/** Integer VND calculation; never silently turn an overflow into a different price. */
public final class VoucherDiscountPolicy {
    private VoucherDiscountPolicy() { }
    public static long discount(String type, long value, Long cap, long subtotal) {
        if (subtotal <= 0 || value <= 0 || !("FIXED".equals(type) || "PERCENT".equals(type))
                || ("PERCENT".equals(type) && value > 100) || (cap != null && cap <= 0)) {
            throw new IllegalArgumentException("Invalid discount");
        }
        long amount = "PERCENT".equals(type) ? Math.multiplyExact(subtotal,value)/100 : value;
        return Math.min(subtotal,cap == null ? amount : Math.min(amount,cap));
    }
}
