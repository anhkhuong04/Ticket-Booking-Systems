package com.lak.moviebooking.voucher.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import com.lak.moviebooking.booking.application.BookingCheckout;
import com.lak.moviebooking.booking.application.BookingCheckoutCommand;
import com.lak.moviebooking.booking.application.BookingPaymentAccess;
import com.lak.moviebooking.booking.application.BookingView;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.payment.application.PaymentManagement;
import com.lak.moviebooking.reservation.application.SeatHoldCommand;
import com.lak.moviebooking.reservation.application.SeatHoldManagement;
import com.lak.moviebooking.reservation.infrastructure.SeatHoldManagementIT;
import com.lak.moviebooking.voucher.application.VoucherRedemption;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class VoucherLifecycleConcurrencyIT extends SeatHoldManagementIT {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private SeatHoldManagement holds;
    @Autowired private BookingCheckout checkout;
    @Autowired private PaymentManagement payments;
    @Autowired private BookingPaymentAccess bookings;
    @Autowired private VoucherRedemption vouchers;
    @Autowired private PlatformTransactionManager transactions;

    @Test
    void unpaidBookingExpiryRestoresQuotaExactlyOnceEvenWhenJobsCompete() throws Exception {
        BookingView booking=booking(); expire(booking.id(),Instant.now().minusSeconds(30));
        race(() -> payments.expireDuePayments(Instant.now()), () -> payments.expireDuePayments(Instant.now()));
        assertThat(jdbc.queryForObject("SELECT usage_count FROM vouchers WHERE code='LIFECYCLE'",Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM bookings WHERE id=?",String.class,booking.id())).isEqualTo("EXPIRED");
        assertThat(payments.expireDuePayments(Instant.now())).isZero();
        assertThat(jdbc.queryForObject("SELECT restoration_reason FROM voucher_redemptions WHERE booking_id=?",String.class,booking.id())).isEqualTo("BOOKING_EXPIRED");
        assertThat(jdbc.queryForObject("SELECT actor_id FROM audit_logs WHERE action='VOUCHER_QUOTA_RESTORED'",UUID.class)).isNull();
    }

    @Test
    void delayedJobUsesHardDeadlineInsteadOfTheTimeTheJobEventuallyRuns() {
        BookingView booking=booking(); Instant deadline=Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS).minusSeconds(30);
        expire(booking.id(),deadline);
        jdbc.update("UPDATE vouchers SET ends_at=? WHERE code='LIFECYCLE'",utc(deadline.plusSeconds(10)));
        payments.expireDuePayments(Instant.now());
        assertThat(jdbc.queryForObject("SELECT usage_count FROM vouchers WHERE code='LIFECYCLE'",Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT restored_at FROM voucher_redemptions WHERE booking_id=?",OffsetDateTime.class,booking.id()).toInstant()).isEqualTo(deadline);
    }

    @Test
    void doesNotRestoreQuotaWhenVoucherEndsExactlyAtHardDeadline() {
        BookingView booking=booking(); Instant deadline=Instant.now().minusSeconds(30);
        expire(booking.id(),deadline);
        jdbc.update("UPDATE vouchers SET ends_at=? WHERE code='LIFECYCLE'",utc(deadline));
        payments.expireDuePayments(Instant.now());
        assertThat(jdbc.queryForObject("SELECT usage_count FROM vouchers WHERE code='LIFECYCLE'",Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT restored_at FROM voucher_redemptions WHERE booking_id=?",OffsetDateTime.class,booking.id())).isNull();
    }

    @Test
    void concurrentRestorationAndRetriesNeverMakeQuotaNegativeOrRestoreItTwice() throws Exception {
        BookingView booking=booking(); Instant at=Instant.now();
        race(() -> vouchers.restoreForRefund(booking.id(),at), () -> vouchers.restoreForRefund(booking.id(),at));
        vouchers.restoreForRefund(booking.id(),at);
        assertThat(jdbc.queryForObject("SELECT usage_count FROM vouchers WHERE code='LIFECYCLE'",Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM voucher_redemptions WHERE restored_at IS NOT NULL",Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='VOUCHER_QUOTA_RESTORED'",Long.class)).isEqualTo(1);
    }

    @Test
    void cancellationRestorationAndItsAuditRollBackWithTheBookingTransition() {
        BookingView booking=booking();
        new TransactionTemplate(transactions).executeWithoutResult(tx -> {
            assertThat(bookings.expirePendingForShowtimeCancellation(booking.id(),Instant.now())).isTrue();
            assertThat(jdbc.queryForObject("SELECT usage_count FROM vouchers WHERE code='LIFECYCLE'",Integer.class)).isZero();
            tx.setRollbackOnly();
        });
        assertThat(jdbc.queryForObject("SELECT usage_count FROM vouchers WHERE code='LIFECYCLE'",Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT status FROM bookings WHERE id=?",String.class,booking.id())).isEqualTo("PENDING_PAYMENT");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='VOUCHER_QUOTA_RESTORED'",Long.class)).isZero();
    }

    @Test
    void checkoutCompetingWithExpiryRestorationKeepsQuotaAndRedemptionsConsistent() throws Exception {
        BookingView expired=booking(); expire(expired.id(),Instant.now().minusSeconds(30));
        var f=fixture();
        jdbc.update("INSERT INTO showtime_prices(id,showtime_id,seat_type,price,source,created_at,updated_at) VALUES(?,?,'STANDARD',90000,'SYSTEM_PROFILE',now(),now())",UUID.randomUUID(),f.showtimeId());
        var hold=holds.create(f.firstUserId(),new SeatHoldCommand(f.showtimeId(),List.of(f.standardSeatId()),UUID.randomUUID().toString()));
        var command=new BookingCheckoutCommand(hold.id(),UUID.randomUUID().toString(),"LIFECYCLE");
        race(() -> payments.expireDuePayments(Instant.now()), () -> {
            try { checkout.checkout(f.firstUserId(),command); }
            catch(ApplicationException exception) {
                if(!"VOUCHER_USAGE_LIMIT_REACHED".equals(exception.code())) throw exception;
            }
        });
        BookingView created=checkout.checkout(f.firstUserId(),command);
        assertThat(created.discountAmount()).isEqualTo(10_000);
        assertThat(jdbc.queryForObject("SELECT status FROM bookings WHERE id=?",String.class,expired.id())).isEqualTo("EXPIRED");
        assertThat(jdbc.queryForObject("SELECT usage_count FROM vouchers WHERE code='LIFECYCLE'",Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM voucher_redemptions WHERE restored_at IS NULL",Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM voucher_redemptions WHERE restored_at IS NOT NULL",Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='VOUCHER_QUOTA_RESTORED'",Long.class)).isEqualTo(1);
    }

    private BookingView booking() {
        var f=fixture();
        jdbc.update("INSERT INTO showtime_prices(id,showtime_id,seat_type,price,source,created_at,updated_at) VALUES(?,?,'STANDARD',90000,'SYSTEM_PROFILE',now(),now())",UUID.randomUUID(),f.showtimeId());
        jdbc.update("INSERT INTO vouchers(id,code,discount_type,discount_value,min_order_amount,usage_limit,per_user_limit,starts_at,ends_at,status,created_at,updated_at) VALUES(?,'LIFECYCLE','FIXED',10000,0,1,1,now()-interval '1 hour',now()+interval '1 day','ACTIVE',now(),now())",UUID.randomUUID());
        var hold=holds.create(f.firstUserId(),new SeatHoldCommand(f.showtimeId(),List.of(f.standardSeatId()),UUID.randomUUID().toString()));
        return checkout.checkout(f.firstUserId(),new BookingCheckoutCommand(hold.id(),UUID.randomUUID().toString(),"LIFECYCLE"));
    }
    private void expire(UUID booking,Instant deadline) {
        jdbc.update("UPDATE bookings SET payment_deadline=?,hard_deadline=? WHERE id=?",utc(deadline.minusSeconds(120)),utc(deadline),booking);
    }
    private OffsetDateTime utc(Instant at) { return at.atOffset(ZoneOffset.UTC); }
    private void race(Runnable first,Runnable second) throws Exception {
        CountDownLatch ready=new CountDownLatch(2),start=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var a=pool.submit(() -> { ready.countDown(); await(start); first.run(); });
            var b=pool.submit(() -> { ready.countDown(); await(start); second.run(); });
            assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue(); start.countDown();
            a.get(10,TimeUnit.SECONDS); b.get(10,TimeUnit.SECONDS);
        }
    }
    private void await(CountDownLatch latch) {
        try { if(!latch.await(10,TimeUnit.SECONDS)) throw new AssertionError("Concurrent test timed out"); }
        catch(InterruptedException e) { Thread.currentThread().interrupt(); throw new AssertionError(e); }
    }
}
