package com.lak.moviebooking.voucher.domain;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
class VoucherDiscountPolicyTests {
    @Test
    void roundsPercentageDownAndAppliesCapAndSubtotalLimits() {
        assertThat(VoucherDiscountPolicy.discount("PERCENT",15,null,90_003)).isEqualTo(13_500);
        assertThat(VoucherDiscountPolicy.discount("PERCENT",20,10_000L,90_000)).isEqualTo(10_000);
        assertThat(VoucherDiscountPolicy.discount("FIXED",100_000,null,90_000)).isEqualTo(90_000);
    }
    @Test
    void rejectsOverflowAndInvalidValuesRatherThanSilentlyChangingThePrice() {
        assertThatThrownBy(() -> VoucherDiscountPolicy.discount("PERCENT",99,null,Long.MAX_VALUE)).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> VoucherDiscountPolicy.discount("PERCENT",101,null,90_000)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> VoucherDiscountPolicy.discount("FIXED",1,null,0)).isInstanceOf(IllegalArgumentException.class);
    }
}
