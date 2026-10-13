package com.lak.moviebooking.reporting.infrastructure;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.ArrayList;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

class ReportingPerformanceIT extends ReportingTestSupport {
    @Test @Transactional
    void explainsCursorQueriesBeforeAndAfterIndexesOnMultiCinemaFinancialFixture() throws Exception {
        var first=fixture();var shows=new ArrayList<UUID>();shows.add(first.showtimeId());
        for(int i=1;i<20;i++) shows.add(fixture().showtimeId());
        for(UUID id:shows) startInPeriod(id);
        for(int i=0;i<shows.size();i++) jdbc.update("INSERT INTO vouchers(id,code,discount_type,discount_value,min_order_amount,usage_count,status,created_at,updated_at) VALUES(?,'BENCH-'||?,'FIXED',10000,0,0,'ACTIVE',now(),now())",shows.get(i),Integer.toString(i));
        String ids="{"+String.join(",",shows.stream().map(UUID::toString).toList())+"}";
        jdbc.update("INSERT INTO seat_holds(id,user_id,showtime_id,status,expires_at,hard_expires_at,created_at,updated_at) SELECT gen_random_uuid(),?,(CAST(? AS uuid[]))[1+(g%20)],'CONSUMED',?,?,?,? FROM generate_series(1,20000) g",first.firstUserId(),ids,at(MIDNIGHT.plusSeconds(300)),at(MIDNIGHT.plusSeconds(300)),at(MIDNIGHT),at(MIDNIGHT));
        jdbc.update("INSERT INTO bookings(id,booking_code,user_id,showtime_id,hold_id,voucher_id,voucher_code_snapshot,subtotal,discount_amount,total_amount,status,payment_deadline,hard_deadline,created_at,updated_at) SELECT gen_random_uuid(),'BENCH-'||h.id,user_id,showtime_id,h.id,showtime_id,v.code,110000,10000,100000,'CANCELLED',?,?,?,? FROM seat_holds h JOIN vouchers v ON v.id=h.showtime_id",at(MIDNIGHT.plusSeconds(120)),at(MIDNIGHT.plusSeconds(300)),at(MIDNIGHT),at(MIDNIGHT));
        jdbc.update("INSERT INTO booking_items(id,booking_id,showtime_seat_id,seat_label_snapshot,seat_type_snapshot,unit_price,created_at) SELECT gen_random_uuid(),b.id,(SELECT ss.id FROM showtime_seats ss JOIN seats s ON s.id=ss.seat_id WHERE ss.showtime_id=b.showtime_id AND s.seat_type='STANDARD' LIMIT 1),'A1','STANDARD',110000,? FROM bookings b",at(MIDNIGHT));
        jdbc.update("INSERT INTO payments(id,booking_id,provider,provider_transaction_id,amount,currency,status,paid_at,expires_at,created_at,updated_at) SELECT gen_random_uuid(),id,'MOCK',id::text,100000,'VND','SUCCESS',?,?,?,? FROM bookings",at(MIDNIGHT),at(MIDNIGHT.plusSeconds(120)),at(MIDNIGHT),at(MIDNIGHT));
        jdbc.update("INSERT INTO refunds(id,booking_id,payment_id,provider,provider_refund_id,amount,reason,status,next_attempt_at,requested_at,refunded_at,created_at,updated_at) SELECT gen_random_uuid(),booking_id,id,'MOCK',id::text,100000,'CUSTOMER_REQUEST','REFUNDED',?,?,?,?,? FROM payments",at(MIDNIGHT.plusSeconds(60)),at(MIDNIGHT.plusSeconds(60)),at(MIDNIGHT.plusSeconds(60)),at(MIDNIGHT.plusSeconds(60)),at(MIDNIGHT.plusSeconds(60)));
        jdbc.execute("ANALYZE bookings");jdbc.execute("ANALYZE booking_items");jdbc.execute("ANALYZE payments");jdbc.execute("ANALYZE refunds");jdbc.execute("ANALYZE showtimes");
        UUID cursor=jdbc.queryForObject("SELECT id FROM bookings WHERE showtime_id=? ORDER BY id OFFSET 499 LIMIT 1",UUID.class,first.showtimeId());
        String sql="SELECT b.id,b.showtime_id,b.voucher_id,b.discount_amount,b.status,b.payment_deadline,(SELECT count(*) FROM booking_items item WHERE item.booking_id=b.id) AS seats FROM bookings b WHERE b.showtime_id=? AND b.id>? ORDER BY b.id LIMIT 500";
        jdbc.execute("DROP INDEX idx_bookings_reporting_showtime_cursor");
        String before=String.join("\n",jdbc.queryForList("EXPLAIN (ANALYZE,BUFFERS) "+sql,String.class,first.showtimeId(),cursor));
        jdbc.execute("CREATE INDEX idx_bookings_reporting_showtime_cursor ON bookings(showtime_id,id)");
        String after=String.join("\n",jdbc.queryForList("EXPLAIN (ANALYZE,BUFFERS) "+sql,String.class,first.showtimeId(),cursor));
        assertThat(after).contains("idx_bookings_reporting_showtime_cursor");
        assertThat(jdbc.queryForList(sql,first.showtimeId(),cursor)).hasSize(500);
        System.out.println("REPORT_EXPLAIN_BEFORE\n"+before+"\nREPORT_EXPLAIN_AFTER\n"+after);
        String voucherSql=sql.replace("b.showtime_id=?","b.voucher_id=?");
        jdbc.execute("DROP INDEX idx_bookings_reporting_voucher_cursor");
        String voucherBefore=String.join("\n",jdbc.queryForList("EXPLAIN (ANALYZE,BUFFERS) "+voucherSql,String.class,first.showtimeId(),cursor));
        jdbc.execute("CREATE INDEX idx_bookings_reporting_voucher_cursor ON bookings(voucher_id,id) WHERE voucher_id IS NOT NULL");
        String voucherAfter=String.join("\n",jdbc.queryForList("EXPLAIN (ANALYZE,BUFFERS) "+voucherSql,String.class,first.showtimeId(),cursor));
        assertThat(voucherAfter).contains("idx_bookings_reporting_voucher_cursor");
        System.out.println("VOUCHER_EXPLAIN_BEFORE\n"+voucherBefore+"\nVOUCHER_EXPLAIN_AFTER\n"+voucherAfter);
        String admin=actor(first.firstUserId(),"SUPER_ADMIN");
        mvc.perform(get("/api/admin/reports/breakdown").header("Authorization","Bearer "+admin).param("from","2026-10-14").param("to","2026-10-14").param("groupBy","CINEMA").param("size","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(20)).andExpect(jsonPath("content.length()").value(1)).andExpect(jsonPath("totals.bookings").value(20000)).andExpect(jsonPath("totals.seatsSold").value(20000)).andExpect(jsonPath("totals.grossRevenue").value(2000000000)).andExpect(jsonPath("totals.refundedAmount").value(2000000000)).andExpect(jsonPath("totals.netRevenue").value(0));
    }
}
