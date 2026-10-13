package com.lak.moviebooking.voucher.infrastructure;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.voucher.application.VoucherReportingQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.stereotype.Component;
@Component
class JdbcVoucherReportingQuery implements VoucherReportingQuery {
    private final NamedParameterJdbcTemplate jdbc;
    JdbcVoucherReportingQuery(JdbcTemplate jdbc) { this.jdbc=new NamedParameterJdbcTemplate(jdbc); }
    @Override public List<VoucherFact> batch(UUID only, UUID after, boolean desc, int limit) {
        if(limit<1 || limit>500) throw new IllegalArgumentException("Invalid reporting batch");var args=new MapSqlParameterSource("limit",limit);String where="TRUE";
        if(only!=null) { where+=" AND id=:only";args.addValue("only",only); }if(after!=null) { where+=" AND id"+(desc?"<":">")+":after";args.addValue("after",after); }
        return jdbc.query("SELECT id,code FROM vouchers WHERE "+where+" ORDER BY id "+(desc?"DESC":"ASC")+" LIMIT :limit",args,(r,n)->new VoucherFact(r.getObject("id",UUID.class),r.getString("code")));
    }
    @Override public Map<UUID,Lifecycle> lifecycle(Set<UUID> ids, Instant from, Instant to) {
        if(ids.isEmpty()) return Map.of();if(ids.size()>500) throw new IllegalArgumentException("Reporting batch too large");Map<UUID,Lifecycle> result=new HashMap<>();
        jdbc.query("SELECT booking_id,CASE WHEN redeemed_at>=:from AND redeemed_at<:to THEN 1 ELSE 0 END AS redeemed,CASE WHEN restored_at>=:from AND restored_at<:to THEN 1 ELSE 0 END AS restored FROM voucher_redemptions WHERE booking_id IN (:ids) AND ((redeemed_at>=:from AND redeemed_at<:to) OR (restored_at>=:from AND restored_at<:to))",new MapSqlParameterSource("ids",ids).addValue("from",from.atOffset(ZoneOffset.UTC)).addValue("to",to.atOffset(ZoneOffset.UTC)),(r)->{result.put(r.getObject("booking_id",UUID.class),new Lifecycle(r.getLong("redeemed"),r.getLong("restored"))); });return Map.copyOf(result);
    }
}
