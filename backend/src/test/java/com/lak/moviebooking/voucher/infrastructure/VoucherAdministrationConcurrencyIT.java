package com.lak.moviebooking.voucher.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.lak.moviebooking.booking.application.BookingCheckout;
import com.lak.moviebooking.booking.application.BookingCheckoutCommand;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.reservation.application.SeatHoldCommand;
import com.lak.moviebooking.reservation.application.SeatHoldManagement;
import com.lak.moviebooking.reservation.infrastructure.SeatHoldManagementIT;
import com.lak.moviebooking.voucher.application.VoucherAdministration;
import com.lak.moviebooking.voucher.application.VoucherWriteCommand;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class VoucherAdministrationConcurrencyIT extends SeatHoldManagementIT {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private SeatHoldManagement holds;
    @Autowired private BookingCheckout checkout;
    @Autowired private VoucherAdministration administration;

    @Test
    void statusUpdateAndCheckoutSerializeOnVoucherRow() throws Exception {
        var fixture=fixture();
        UUID voucher=administration.create(fixture.firstUserId(),new VoucherWriteCommand(
                "RACE", "FIXED", 10000, 0, null, null, null, 1, 1,
                "ACTIVE",List.of(),List.of(),0L)).id();
        jdbc.update("INSERT INTO showtime_prices(id,showtime_id,seat_type,price,source,created_at,updated_at) VALUES(?,?,'STANDARD',90000,'SYSTEM_PROFILE',now(),now())",
                UUID.randomUUID(),fixture.showtimeId());
        var hold=holds.create(fixture.firstUserId(),new SeatHoldCommand(
                fixture.showtimeId(),List.of(fixture.standardSeatId()),UUID.randomUUID().toString()));
        var command=new BookingCheckoutCommand(hold.id(),UUID.randomUUID().toString(),"RACE");
        CountDownLatch ready=new CountDownLatch(2), start=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var checkoutResult=pool.submit(() -> {
                ready.countDown(); await(start);
                try { checkout.checkout(fixture.firstUserId(),command); return true; }
                catch(ApplicationException exception) {
                    assertThat(exception.code()).isEqualTo("VOUCHER_NOT_APPLICABLE"); return false;
                }
            });
            var updateResult=pool.submit(() -> {
                ready.countDown(); await(start);
                try { administration.setStatus(fixture.firstUserId(),voucher,0,"INACTIVE"); return true; }
                catch(ApplicationException exception) {
                    assertThat(exception.code()).isEqualTo("VOUCHER_VERSION_CONFLICT"); return false;
                }
            });
            assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue(); start.countDown();
            boolean checkedOut=checkoutResult.get(20,TimeUnit.SECONDS);
            boolean deactivated=updateResult.get(20,TimeUnit.SECONDS);
            assertThat(checkedOut).isNotEqualTo(deactivated);
            assertThat(jdbc.queryForObject("SELECT version FROM vouchers WHERE id=?",Long.class,voucher)).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT usage_count FROM vouchers WHERE id=?",Integer.class,voucher)).isEqualTo(checkedOut ? 1 : 0);
            assertThat(jdbc.queryForObject("SELECT count(*) FROM voucher_redemptions WHERE voucher_id=?",Long.class,voucher)).isEqualTo(checkedOut ? 1 : 0);
            assertThat(jdbc.queryForObject("SELECT status FROM vouchers WHERE id=?",String.class,voucher)).isEqualTo(deactivated ? "INACTIVE" : "ACTIVE");
        }
    }

    private void await(CountDownLatch latch) {
        try { assertThat(latch.await(10,TimeUnit.SECONDS)).isTrue(); }
        catch(InterruptedException exception) { Thread.currentThread().interrupt(); throw new AssertionError(exception); }
    }

    @Test
    void ruleUpdateAndCheckoutKeepTheCommittedDiscountSnapshot() throws Exception {
        var fixture = fixture();
        UUID voucher = administration.create(fixture.firstUserId(), new VoucherWriteCommand(
                "RULE-RACE", "FIXED", 10000, 0, null, null, null, 10, 1,
                "ACTIVE", List.of(), List.of(), 0L)).id();
        jdbc.update("INSERT INTO showtime_prices(id,showtime_id,seat_type,price,source,created_at,updated_at) VALUES(?,?,'STANDARD',90000,'SYSTEM_PROFILE',now(),now())",
                UUID.randomUUID(), fixture.showtimeId());
        var hold = holds.create(fixture.firstUserId(), new SeatHoldCommand(
                fixture.showtimeId(), List.of(fixture.standardSeatId()), UUID.randomUUID().toString()));
        var changed = new VoucherWriteCommand("RULE-RACE", "FIXED", 20000, 0, null, null, null,
                10, 1, "ACTIVE", List.of(), List.of(), 0L);
        CountDownLatch ready = new CountDownLatch(2), start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var bookingResult = pool.submit(() -> {
                ready.countDown(); await(start);
                return checkout.checkout(fixture.firstUserId(), new BookingCheckoutCommand(
                        hold.id(), UUID.randomUUID().toString(), "RULE-RACE"));
            });
            var updateResult = pool.submit(() -> {
                ready.countDown(); await(start);
                try {
                    administration.update(fixture.firstUserId(), voucher, changed);
                    return true;
                } catch (ApplicationException exception) {
                    assertThat(exception.code()).isEqualTo("VOUCHER_VERSION_CONFLICT");
                    return false;
                }
            });
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue(); start.countDown();
            var booking = bookingResult.get(20, TimeUnit.SECONDS);
            boolean updated = updateResult.get(20, TimeUnit.SECONDS);
            long discount = updated ? 20000 : 10000;
            assertThat(jdbc.queryForObject("SELECT version FROM vouchers WHERE id=?", Long.class, voucher))
                    .isEqualTo(updated ? 2 : 1);
            assertThat(jdbc.queryForObject("SELECT usage_count FROM vouchers WHERE id=?", Integer.class, voucher)).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT discount_amount FROM bookings WHERE id=?", Long.class, booking.id())).isEqualTo(discount);
            assertThat(jdbc.queryForObject("SELECT discount_amount FROM voucher_redemptions WHERE booking_id=?", Long.class, booking.id())).isEqualTo(discount);
        }
    }
}
