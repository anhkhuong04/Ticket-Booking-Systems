package com.lak.moviebooking.reporting.infrastructure;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class VoucherReportingIT extends ReportingTestSupport {
    @Test void retainsPaidDiscountSnapshotAfterRestorationAndScopesLifecycleFacts() throws Exception {
        var a=fixture(); var b=fixture(); UUID voucher=UUID.randomUUID();
        jdbc.update("INSERT INTO vouchers(id,code,discount_type,discount_value,min_order_amount,usage_count,status,created_at,updated_at) VALUES(?,'REPORTSALE','FIXED',20000,0,0,'ACTIVE',now(),now())",voucher);
        var paid=booking(a,List.of(a.standardSeatId(),a.coupleSeatOneId(),a.coupleSeatTwoId()),"CANCELLED",90000,10000,voucher);
        var p=payment(paid,90000,MIDNIGHT,"SUCCESS");refund(paid,p,90000,MIDNIGHT.plusSeconds(60));
        jdbc.update("INSERT INTO voucher_redemptions(id,voucher_id,user_id,booking_id,discount_amount,redeemed_at,restored_at,restoration_reason,cinema_id) VALUES(?,?,?,?,?,?,?,'REFUND_REQUESTED',?)",UUID.randomUUID(),voucher,a.firstUserId(),paid,10000,at(MIDNIGHT),at(MIDNIGHT.plusSeconds(60)),cinema(a.showtimeId()));
        var cross=booking(b,List.of(b.standardSeatId()),"PAID",80000,20000,voucher);payment(cross,80000,MIDNIGHT,"SUCCESS");
        jdbc.update("INSERT INTO voucher_redemptions(id,voucher_id,user_id,booking_id,discount_amount,redeemed_at,cinema_id) VALUES(?,?,?,?,?,?,?)",UUID.randomUUID(),voucher,b.firstUserId(),cross,20000,at(MIDNIGHT),cinema(b.showtimeId()));
        jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES(?,?,now())",a.firstUserId(),cinema(a.showtimeId()));
        String manager=actor(a.firstUserId(),"CINEMA_MANAGER");
        mvc.perform(get("/api/admin/reports/vouchers").header("Authorization","Bearer "+manager).param("from","2026-10-14").param("to","2026-10-14"))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(1)).andExpect(jsonPath("totals.paidBookings").value(1)).andExpect(jsonPath("totals.paidSeats").value(3))
                .andExpect(jsonPath("totals.discountGranted").value(10000)).andExpect(jsonPath("totals.grossRevenue").value(90000)).andExpect(jsonPath("totals.refundedAmount").value(90000)).andExpect(jsonPath("totals.netRevenue").value(0))
                .andExpect(jsonPath("totals.redemptions").value(1)).andExpect(jsonPath("totals.restorations").value(1)).andExpect(jsonPath("content[0].code").value("REPORTSALE")).andExpect(jsonPath("content[0].usageCount").doesNotExist());
        mvc.perform(get("/api/admin/reports/vouchers").header("Authorization","Bearer "+manager).param("from","2026-10-14").param("to","2026-10-14").param("movieId",movie(b.showtimeId()).toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("totals.discountGranted").value(0)).andExpect(jsonPath("totals.redemptions").value(0));
    }
}
