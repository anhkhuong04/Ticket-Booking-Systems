package com.lak.moviebooking.voucher.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.lak.moviebooking.audit.application.AuditLogWriter;
import com.lak.moviebooking.audit.application.AuditRecord;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.voucher.application.VoucherAdminView;
import com.lak.moviebooking.voucher.application.VoucherAdministration;
import com.lak.moviebooking.voucher.application.VoucherSearchCriteria;
import com.lak.moviebooking.voucher.application.VoucherSearchResult;
import com.lak.moviebooking.voucher.application.VoucherWriteCommand;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class JdbcVoucherAdministration implements VoucherAdministration {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Map<String, String> SORT_COLUMNS = Map.of(
            "code", "code", "startsAt", "starts_at", "endsAt", "ends_at",
            "usageCount", "usage_count", "createdAt", "created_at");
    private static final String COLUMNS = """
            SELECT v.id,v.code,v.discount_type,v.discount_value,v.min_order_amount,v.max_discount_amount,
                   v.starts_at,v.ends_at,v.usage_limit,v.usage_count,v.per_user_limit,v.status,
                   v.version,v.created_at,v.updated_at,
                   EXISTS(SELECT 1 FROM voucher_redemptions r WHERE r.voucher_id=v.id) AS has_redemptions
            FROM vouchers v
            """;
    private final JdbcTemplate jdbc;
    private final AuditLogWriter audit;
    private final Clock clock;

    JdbcVoucherAdministration(JdbcTemplate jdbc, AuditLogWriter audit, Clock clock) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public VoucherSearchResult search(VoucherSearchCriteria criteria) {
        if (criteria == null || criteria.page() < 0 || criteria.size() < 1 || criteria.size() > 100
                || criteria.from() != null && criteria.to() != null && criteria.from().isAfter(criteria.to())
                || criteria.status() != null && !Set.of("ACTIVE", "INACTIVE").contains(criteria.status())) {
            throw ApplicationException.businessRule("INVALID_VOUCHER_SEARCH", "Voucher search is invalid");
        }
        String[] sort = criteria.sort().split(",", -1);
        if (sort.length != 2 || !SORT_COLUMNS.containsKey(sort[0])
                || !(sort[1].equals("asc") || sort[1].equals("desc"))) {
            throw ApplicationException.businessRule("INVALID_VOUCHER_SORT", "Voucher sort is invalid");
        }
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (criteria.query() != null && !criteria.query().isBlank()) {
            where.append(" AND v.code LIKE ? ESCAPE '\\'");
            args.add("%" + escapeLike(criteria.query().trim().toUpperCase(Locale.ROOT)) + "%");
        }
        if (criteria.status() != null) {
            where.append(" AND v.status=?"); args.add(criteria.status());
        }
        if (criteria.from() != null) {
            where.append(" AND (v.ends_at IS NULL OR v.ends_at>?)"); args.add(atUtc(startOfDay(criteria.from())));
        }
        if (criteria.to() != null) {
            where.append(" AND (v.starts_at IS NULL OR v.starts_at<?)"); args.add(atUtc(startOfDay(criteria.to().plusDays(1))));
        }
        Long count = jdbc.queryForObject("SELECT count(*) FROM vouchers v" + where, Long.class, args.toArray());
        long total = count == null ? 0 : count;
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(criteria.size()); pageArgs.add((long) criteria.page() * criteria.size());
        List<UUID> ids = jdbc.query("SELECT v.id FROM vouchers v" + where + " ORDER BY v."
                        + SORT_COLUMNS.get(sort[0]) + " " + sort[1].toUpperCase(Locale.ROOT)
                        + ", v.id ASC LIMIT ? OFFSET ?",
                (rs, row) -> rs.getObject(1, UUID.class), pageArgs.toArray());
        List<VoucherAdminView> content = ids.stream().map(this::find).toList();
        return new VoucherSearchResult(content, criteria.page(), criteria.size(), total,
                (int) ((total + criteria.size() - 1) / criteria.size()));
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public VoucherAdminView find(UUID id) {
        return load(id, false);
    }

    @Override
    @Transactional
    public VoucherAdminView create(UUID actorId, VoucherWriteCommand command) {
        validate(command, false);
        UUID id = UUID.randomUUID();
        OffsetDateTime now = now();
        try {
            jdbc.update("""
                    INSERT INTO vouchers (id,code,discount_type,discount_value,min_order_amount,max_discount_amount,
                      starts_at,ends_at,usage_limit,usage_count,per_user_limit,status,version,created_at,updated_at)
                    VALUES (?,?,?,?,?,?,?,?,?,0,?,?,0,?,?)
                    """, id, normalize(command.code()), command.discountType(), command.discountValue(),
                    command.minOrderAmount(), command.maxDiscountAmount(), atUtc(command.startsAt()),
                    atUtc(command.endsAt()), command.usageLimit(), command.perUserLimit(), command.status(), now, now);
        } catch (DataIntegrityViolationException exception) {
            throw ApplicationException.conflict("VOUCHER_CODE_EXISTS", "Voucher code already exists");
        }
        replaceScopes(id, command);
        audit.record(new AuditRecord(actorId, "VOUCHER_CREATED", "voucher", id,
                AuditRecord.Scope.GLOBAL, null, null, Map.of("status", command.status(), "version", "0")));
        return load(id, false);
    }

    @Override
    @Transactional
    public VoucherAdminView update(UUID actorId, UUID id, VoucherWriteCommand command) {
        validate(command, true);
        VoucherAdminView before = load(id, true);
        requireVersion(before, command.version());
        if (!before.code().equals(normalize(command.code()))) {
            throw ApplicationException.businessRule("VOUCHER_CODE_IMMUTABLE", "Voucher code cannot be changed");
        }
        boolean used = before.hasRedemptions();
        if (used && (!before.discountType().equals(command.discountType())
                || before.discountValue() != command.discountValue()
                || before.minOrderAmount() != command.minOrderAmount()
                || !java.util.Objects.equals(before.maxDiscountAmount(), command.maxDiscountAmount())
                || !java.util.Objects.equals(before.startsAt(), command.startsAt())
                || !java.util.Objects.equals(before.endsAt(), command.endsAt())
                || !java.util.Objects.equals(before.perUserLimit(), command.perUserLimit())
                || !Set.copyOf(before.movieIds()).equals(Set.copyOf(command.movieIds()))
                || !Set.copyOf(before.cinemaIds()).equals(Set.copyOf(command.cinemaIds())))) {
            throw ApplicationException.businessRule("VOUCHER_RULES_IMMUTABLE", "Redeemed voucher rules cannot be changed");
        }
        if (command.usageLimit() != null && command.usageLimit() < before.usageCount()
                || used && before.usageLimit() == null && command.usageLimit() != null
                || used && before.usageLimit() != null && command.usageLimit() != null
                   && command.usageLimit() < before.usageLimit()) {
            throw ApplicationException.businessRule("VOUCHER_QUOTA_INVALID", "Voucher quota cannot be reduced");
        }
        jdbc.update("""
                UPDATE vouchers SET discount_type=?,discount_value=?,min_order_amount=?,max_discount_amount=?,
                  starts_at=?,ends_at=?,usage_limit=?,per_user_limit=?,status=?,version=version+1,updated_at=?
                WHERE id=?
                """, command.discountType(), command.discountValue(), command.minOrderAmount(),
                command.maxDiscountAmount(), atUtc(command.startsAt()), atUtc(command.endsAt()),
                command.usageLimit(), command.perUserLimit(), command.status(), now(), id);
        if (!used) replaceScopes(id, command);
        VoucherAdminView after = load(id, false);
        audit.record(new AuditRecord(actorId, "VOUCHER_UPDATED", "voucher", id,
                AuditRecord.Scope.GLOBAL, null, null, changes(before, after)));
        return after;
    }

    @Override
    @Transactional
    public VoucherAdminView setStatus(UUID actorId, UUID id, long version, String status) {
        if (status == null || !Set.of("ACTIVE", "INACTIVE").contains(status)) {
            throw ApplicationException.businessRule("INVALID_VOUCHER", "Voucher status is invalid");
        }
        VoucherAdminView before = load(id, true);
        requireVersion(before, version);
        jdbc.update("UPDATE vouchers SET status=?,version=version+1,updated_at=? WHERE id=?", status, now(), id);
        audit.record(new AuditRecord(actorId, "VOUCHER_STATUS_CHANGED", "voucher", id,
                AuditRecord.Scope.GLOBAL, null, null,
                Map.of("beforeStatus", before.status(), "afterStatus", status,
                        "version", Long.toString(before.version() + 1))));
        return load(id, false);
    }

    private VoucherAdminView load(UUID id, boolean lock) {
        String sql = COLUMNS + " WHERE v.id=?" + (lock ? " FOR UPDATE OF v" : "");
        VoucherAdminView row = jdbc.query(sql, this::map, id).stream().findFirst()
                .orElseThrow(() -> ApplicationException.notFound("VOUCHER_NOT_FOUND", "Voucher was not found"));
        List<UUID> movies = scopeIds("voucher_movies", "movie_id", id);
        List<UUID> cinemas = scopeIds("voucher_cinemas", "cinema_id", id);
        return new VoucherAdminView(row.id(), row.code(), row.discountType(), row.discountValue(),
                row.minOrderAmount(), row.maxDiscountAmount(), row.startsAt(), row.endsAt(),
                row.usageLimit(), row.usageCount(), row.perUserLimit(), row.status(), movies, cinemas,
                row.version(), row.hasRedemptions(), row.createdAt(), row.updatedAt());
    }

    private VoucherAdminView map(ResultSet rs, int row) throws SQLException {
        return new VoucherAdminView(rs.getObject("id", UUID.class), rs.getString("code"),
                rs.getString("discount_type"), rs.getLong("discount_value"), rs.getLong("min_order_amount"),
                rs.getObject("max_discount_amount", Long.class), instant(rs, "starts_at"), instant(rs, "ends_at"),
                rs.getObject("usage_limit", Integer.class), rs.getInt("usage_count"),
                rs.getObject("per_user_limit", Integer.class), rs.getString("status"), List.of(), List.of(),
                rs.getLong("version"), rs.getBoolean("has_redemptions"), instant(rs, "created_at"),
                instant(rs, "updated_at"));
    }

    private List<UUID> scopeIds(String table, String column, UUID id) {
        // Identifiers are fixed private literals; only the voucher ID comes from the caller.
        return jdbc.query("SELECT " + column + " FROM " + table + " WHERE voucher_id=? ORDER BY " + column,
                (rs, row) -> rs.getObject(1, UUID.class), id);
    }

    private void replaceScopes(UUID id, VoucherWriteCommand command) {
        jdbc.update("DELETE FROM voucher_movies WHERE voucher_id=?", id);
        jdbc.update("DELETE FROM voucher_cinemas WHERE voucher_id=?", id);
        try {
            for (UUID movie : command.movieIds()) jdbc.update("INSERT INTO voucher_movies(voucher_id,movie_id) VALUES (?,?)", id, movie);
            for (UUID cinema : command.cinemaIds()) jdbc.update("INSERT INTO voucher_cinemas(voucher_id,cinema_id) VALUES (?,?)", id, cinema);
        } catch (DataIntegrityViolationException exception) {
            throw ApplicationException.businessRule("INVALID_VOUCHER_SCOPE", "Voucher scope contains an invalid ID");
        }
    }

    private void validate(VoucherWriteCommand command, boolean update) {
        if (command == null || command.code() == null || command.code().isBlank()
                || normalize(command.code()).length() > 64
                || command.discountType() == null || !Set.of("FIXED", "PERCENT").contains(command.discountType())
                || command.discountType().equals("PERCENT") && (command.discountValue() < 1 || command.discountValue() > 100)
                || command.discountType().equals("FIXED") && command.discountValue() <= 0
                || command.minOrderAmount() < 0
                || command.maxDiscountAmount() != null && (!command.discountType().equals("PERCENT") || command.maxDiscountAmount() <= 0)
                || command.startsAt() != null && command.endsAt() != null && !command.endsAt().isAfter(command.startsAt())
                || command.usageLimit() != null && command.usageLimit() <= 0
                || command.perUserLimit() != null && command.perUserLimit() <= 0
                || command.status() == null || !Set.of("ACTIVE", "INACTIVE").contains(command.status())
                || command.movieIds() == null || command.cinemaIds() == null
                || command.movieIds().size() > 50 || command.cinemaIds().size() > 50
                || command.movieIds().stream().anyMatch(java.util.Objects::isNull)
                || command.cinemaIds().stream().anyMatch(java.util.Objects::isNull)
                || Set.copyOf(command.movieIds()).size() != command.movieIds().size()
                || Set.copyOf(command.cinemaIds()).size() != command.cinemaIds().size()
                || update && (command.version() == null || command.version() < 0)
                || !update && command.version() != null && command.version() != 0) {
            throw ApplicationException.businessRule("INVALID_VOUCHER", "Voucher data is invalid");
        }
    }

    private void requireVersion(VoucherAdminView row, long version) {
        if (row.version() != version) {
            throw ApplicationException.conflict("VOUCHER_VERSION_CONFLICT", "Voucher has changed; reload before saving");
        }
    }

    private Map<String, String> changes(VoucherAdminView before, VoucherAdminView after) {
        Map<String, String> fields = new java.util.LinkedHashMap<>();
        fields.put("version", Long.toString(after.version()));
        change(fields, "Status", before.status(), after.status());
        change(fields, "DiscountType", before.discountType(), after.discountType());
        change(fields, "DiscountValue", before.discountValue(), after.discountValue());
        change(fields, "MinOrderAmount", before.minOrderAmount(), after.minOrderAmount());
        change(fields, "MaxDiscountAmount", before.maxDiscountAmount(), after.maxDiscountAmount());
        change(fields, "UsageLimit", before.usageLimit(), after.usageLimit());
        change(fields, "PerUserLimit", before.perUserLimit(), after.perUserLimit());
        change(fields, "StartsAt", before.startsAt(), after.startsAt());
        change(fields, "EndsAt", before.endsAt(), after.endsAt());
        change(fields, "MovieIds", before.movieIds(), after.movieIds());
        change(fields, "CinemaIds", before.cinemaIds(), after.cinemaIds());
        return fields;
    }

    private void change(Map<String, String> fields, String name, Object before, Object after) {
        if (!java.util.Objects.equals(before, after)) {
            fields.put("before" + name, String.valueOf(before));
            fields.put("after" + name, String.valueOf(after));
        }
    }

    private String normalize(String code) { return code.trim().toUpperCase(Locale.ROOT); }
    private String escapeLike(String value) { return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"); }
    private Instant startOfDay(LocalDate date) { return date.atStartOfDay(VIETNAM).toInstant(); }
    private OffsetDateTime now() { return atUtc(clock.instant()); }
    private OffsetDateTime atUtc(Instant at) { return at == null ? null : at.atOffset(ZoneOffset.UTC); }
    private Instant instant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime at = rs.getObject(column, OffsetDateTime.class);
        return at == null ? null : at.toInstant();
    }
}
