package com.lak.moviebooking.voucher.infrastructure;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.Map;
import com.lak.moviebooking.audit.application.AuditLogWriter;
import com.lak.moviebooking.audit.application.AuditRecord;
import com.lak.moviebooking.voucher.application.VoucherRestorationReason;

import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.voucher.application.AppliedVoucher;
import com.lak.moviebooking.voucher.application.VoucherRedemption;
import com.lak.moviebooking.voucher.application.VoucherRedemptionCommand;
import com.lak.moviebooking.voucher.application.VoucherPreview;
import com.lak.moviebooking.voucher.application.VoucherEligibilityContext;
import com.lak.moviebooking.voucher.application.VoucherEvaluation;
import com.lak.moviebooking.voucher.domain.VoucherDiscountPolicy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class JdbcVoucherRedemption implements VoucherRedemption, VoucherPreview {

    private static final String ACTIVE = "ACTIVE";
    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;
    private final AuditLogWriter audit;

    JdbcVoucherRedemption(JdbcTemplate jdbcTemplate, Clock clock, AuditLogWriter audit) {
        this.jdbcTemplate = jdbcTemplate;
        this.clock = clock;
        this.audit = audit;
    }

    @Override
    @Transactional
    public AppliedVoucher redeem(VoucherRedemptionCommand command) {
        validate(command);
        Instant now = clock.instant();
        VoucherRow voucher = lockByCode(command.voucherCode());
        long discount = evaluate(voucher,command.userId(),command.context(),now);
        incrementUsage(voucher, now);
        jdbcTemplate.update("""
                INSERT INTO voucher_redemptions (id,voucher_id,booking_id,user_id,discount_amount,redeemed_at,cinema_id)
                VALUES (?,?,?,?,?,?,?)
                """, UUID.randomUUID(), voucher.id(), command.bookingId(), command.userId(), discount, atUtc(now),command.context().cinemaId());
        audit.record(new AuditRecord(command.userId(),"VOUCHER_REDEEMED","voucher",voucher.id(),
                AuditRecord.Scope.CINEMA,command.context().cinemaId(),null,
                Map.of("bookingId",command.bookingId().toString(),"discountAmount",Long.toString(discount))));
        return new AppliedVoucher(voucher.id(), voucher.code(), discount);
    }

    @Override
    @Transactional(readOnly = true)
    public VoucherEvaluation preview(UUID userId, String code, VoucherEligibilityContext context) {
        if (userId == null || code == null || code.isBlank() || code.length() > 64 || context == null) throw notApplicable();
        VoucherRow voucher=jdbcTemplate.query("""
                SELECT id,code,discount_type,discount_value,max_discount_amount,min_order_amount,usage_limit,usage_count,
                       per_user_limit,starts_at,ends_at,status FROM vouchers WHERE code=?
                """,this::mapVoucher,code.trim().toUpperCase(java.util.Locale.ROOT)).stream().findFirst().orElseThrow(this::notApplicable);
        return new VoucherEvaluation(voucher.id(),voucher.code(),evaluate(voucher,userId,context,clock.instant()));
    }

    @Override
    @Transactional
    public void restoreForRefund(UUID bookingId, Instant now) {
        releaseForTerminalBooking(bookingId,now,VoucherRestorationReason.REFUND_REQUESTED);
    }

    @Override
    @Transactional
    public void releaseForTerminalBooking(UUID bookingId, Instant terminalAt, VoucherRestorationReason reason) {
        if(bookingId==null || terminalAt==null || reason==null) throw new IllegalArgumentException("Invalid voucher restoration");
        // Checkout locks voucher first; every restore path must use the same order.
        UUID voucherId=jdbcTemplate.query("SELECT voucher_id FROM voucher_redemptions WHERE booking_id=?",
                (r,n)->r.getObject("voucher_id",UUID.class),bookingId).stream().findFirst().orElse(null);
        if(voucherId==null) return;
        VoucherRow voucher=jdbcTemplate.query("""
                SELECT id,code,discount_type,discount_value,max_discount_amount,min_order_amount,usage_limit,usage_count,
                       per_user_limit,starts_at,ends_at,status FROM vouchers WHERE id=? FOR UPDATE
                """,this::mapVoucher,voucherId).stream().findFirst().orElseThrow();
        RedemptionRow redemption = jdbcTemplate.query("""
                SELECT id,user_id,cinema_id,restored_at FROM voucher_redemptions WHERE booking_id=? FOR UPDATE
                """, (resultSet, rowNumber) -> new RedemptionRow(
                resultSet.getObject("id", UUID.class), resultSet.getObject("user_id", UUID.class),
                resultSet.getObject("cinema_id",UUID.class), nullableInstant(resultSet, "restored_at")), bookingId)
                .stream().findFirst().orElse(null);
        if (redemption == null || redemption.restoredAt() != null
                || (voucher.endsAt() != null && !terminalAt.isBefore(voucher.endsAt()))) return;
        int updated = jdbcTemplate.update("""
                UPDATE vouchers SET usage_count=usage_count-1,version=version+1,updated_at=?
                WHERE id=? AND usage_count > 0
                """, atUtc(clock.instant()), voucherId);
        if (updated != 1) throw new IllegalStateException("Voucher usage count cannot be restored");
        jdbcTemplate.update("UPDATE voucher_redemptions SET restored_at=?,restoration_reason=? WHERE id=? AND restored_at IS NULL",
                atUtc(terminalAt),reason.name(), redemption.id());
        audit.record(new AuditRecord(reason==VoucherRestorationReason.REFUND_REQUESTED ? redemption.userId() : null,
                "VOUCHER_QUOTA_RESTORED","voucher",voucherId,
                redemption.cinemaId()==null ? AuditRecord.Scope.UNKNOWN : AuditRecord.Scope.CINEMA,
                redemption.cinemaId(),null,Map.of("bookingId",bookingId.toString(),"restorationReason",reason.name())));
    }

    private VoucherRow lockByCode(String code) {
        return jdbcTemplate.query("""
                SELECT id,code,discount_type,discount_value,max_discount_amount,min_order_amount,usage_limit,usage_count,
                       per_user_limit,starts_at,ends_at,status
                FROM vouchers WHERE code=? FOR UPDATE
                """, this::mapVoucher, code).stream().findFirst()
                .orElseThrow(() -> notApplicable());
    }

    private long evaluate(VoucherRow voucher, UUID userId, VoucherEligibilityContext context, Instant now) {
        if (!ACTIVE.equals(voucher.status())
                || (voucher.startsAt() != null && now.isBefore(voucher.startsAt()))
                || (voucher.endsAt() != null && !now.isBefore(voucher.endsAt()))
                || context.subtotal() < voucher.minOrderAmount()
                || !matchesScope("voucher_movies","movie_id",voucher.id(),context.movieId())
                || !matchesScope("voucher_cinemas","cinema_id",voucher.id(),context.cinemaId())) {
            throw notApplicable();
        }
        if (voucher.usageLimit() != null && voucher.usageCount() >= voucher.usageLimit()) {
            throw ApplicationException.businessRule("VOUCHER_USAGE_LIMIT_REACHED", "Voucher usage limit has been reached");
        }
        if (voucher.perUserLimit() != null && redemptionsByUser(voucher.id(), userId) >= voucher.perUserLimit()) {
            throw ApplicationException.businessRule("VOUCHER_PER_USER_LIMIT_REACHED", "Voucher usage limit has been reached for this user");
        }
        long discount=discount(voucher,context.subtotal());
        if (discount <= 0) throw ApplicationException.businessRule("VOUCHER_DISCOUNT_INVALID","Voucher discount is invalid");
        if (discount == context.subtotal()) throw ApplicationException.businessRule("VOUCHER_ZERO_TOTAL_UNSUPPORTED","This voucher cannot be used for this booking total");
        return discount;
    }

    private boolean matchesScope(String table, String column, UUID voucherId, UUID entityId) {
        // Table/column are fixed internal constants, never values from an HTTP request.
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT NOT EXISTS(SELECT 1 FROM " + table
                + " WHERE voucher_id=?) OR EXISTS(SELECT 1 FROM " + table + " WHERE voucher_id=? AND " + column + "=?)",
                Boolean.class,voucherId,voucherId,entityId));
    }

    private int redemptionsByUser(UUID voucherId, UUID userId) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT count(*) FROM voucher_redemptions WHERE voucher_id=? AND user_id=? AND restored_at IS NULL
                """, Integer.class, voucherId, userId);
        return count == null ? 0 : count;
    }

    private long discount(VoucherRow voucher, long subtotal) {
        try {
            return VoucherDiscountPolicy.discount(voucher.discountType(),voucher.discountValue(),voucher.maxDiscountAmount(),subtotal);
        }
        catch (ArithmeticException | IllegalArgumentException exception) {
            throw ApplicationException.businessRule("VOUCHER_DISCOUNT_INVALID", "Voucher discount is invalid");
        }
    }

    private void incrementUsage(VoucherRow voucher, Instant now) {
        int updated = jdbcTemplate.update("""
            UPDATE vouchers SET usage_count=usage_count+1,version=version+1,updated_at=?
                WHERE id=? AND usage_count=?
                """, atUtc(now), voucher.id(), voucher.usageCount());
        if (updated != 1) {
            throw ApplicationException.conflict("VOUCHER_USAGE_CONFLICT", "Voucher usage could not be recorded");
        }
    }

    private void validate(VoucherRedemptionCommand command) {
        if (command == null || command.userId() == null || command.bookingId() == null
                || command.voucherCode() == null || command.voucherCode().isBlank() || command.context() == null) {
            throw ApplicationException.businessRule("INVALID_VOUCHER_REDEMPTION", "Voucher redemption is invalid");
        }
    }

    private ApplicationException notApplicable() {
        return ApplicationException.businessRule("VOUCHER_NOT_APPLICABLE", "Voucher is not applicable");
    }

    private VoucherRow mapVoucher(java.sql.ResultSet resultSet, int rowNumber) throws java.sql.SQLException {
        return new VoucherRow(resultSet.getObject("id", UUID.class), resultSet.getString("code"),
                resultSet.getString("discount_type"), resultSet.getLong("discount_value"),
                resultSet.getObject("max_discount_amount", Long.class), resultSet.getLong("min_order_amount"),
                resultSet.getObject("usage_limit", Integer.class), resultSet.getInt("usage_count"),
                resultSet.getObject("per_user_limit", Integer.class), nullableInstant(resultSet, "starts_at"),
                nullableInstant(resultSet, "ends_at"), resultSet.getString("status"));
    }

    private Instant nullableInstant(java.sql.ResultSet resultSet, String column) throws java.sql.SQLException {
        OffsetDateTime value = resultSet.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private OffsetDateTime atUtc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private record VoucherRow(
            UUID id, String code, String discountType, long discountValue, Long maxDiscountAmount,
            long minOrderAmount, Integer usageLimit, int usageCount, Integer perUserLimit,
            Instant startsAt, Instant endsAt, String status) {
    }

    private record RedemptionRow(UUID id, UUID userId, UUID cinemaId, Instant restoredAt) {
    }
}
