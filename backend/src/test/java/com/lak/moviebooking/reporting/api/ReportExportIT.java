package com.lak.moviebooking.reporting.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import com.lak.moviebooking.payment.application.PaymentReportingQuery;
import com.lak.moviebooking.reporting.infrastructure.ReportingTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class ReportExportIT extends ReportingTestSupport {
    @MockitoSpyBean PaymentReportingQuery payments;
    @Autowired PlatformTransactionManager transactions;
    private MockHttpServletRequestBuilder export(String token) {
        return get("/api/admin/reports/export").header("Authorization","Bearer "+token).accept("text/csv","application/json").header("X-Request-Id","csv-report-test")
                .param("from","2026-10-14").param("to","2026-10-14").param("report","BREAKDOWN");
    }
    @Test void exportsAllFilteredRowsWithScopeUnicodeFormulaAndNegativeNumericMoney() throws Exception {
        var a=fixture();var b=fixture();var other=fixture();startInPeriod(a.showtimeId());startInPeriod(b.showtimeId());startInPeriod(other.showtimeId());
        for(UUID show:List.of(a.showtimeId(),b.showtimeId())) jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES(?,?,now())",a.firstUserId(),cinema(show));
        String label="=Phim Việt, \"vé\"\nDòng hai";
        jdbc.update("UPDATE movies SET title=? WHERE id=?",label,movie(a.showtimeId()));
        var booking=booking(a,List.of(a.standardSeatId()),"CANCELLED",100000,0,null);
        var paid=payment(booking,100000,MIDNIGHT.minusSeconds(60),"SUCCESS");refund(booking,paid,100000,MIDNIGHT.plusSeconds(60));
        String manager=actor(a.firstUserId(),"CINEMA_MANAGER");
        mvc.perform(get("/api/admin/reports/breakdown").header("Authorization","Bearer "+manager).param("from","2026-10-14").param("to","2026-10-14").param("groupBy","SHOWTIME").param("size","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(2)).andExpect(jsonPath("content.length()").value(1));
        var response=mvc.perform(export(manager).param("groupBy","SHOWTIME").param("page","1").param("size","1"))
                .andExpect(status().isOk()).andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition","attachment; filename=\"reports-breakdown.csv\""))
                .andExpect(header().string("Cache-Control","no-store")).andReturn().getResponse();
        assertThat(response.getContentAsByteArray()).startsWith((byte)0xef,(byte)0xbb,(byte)0xbf);
        String csv=new String(response.getContentAsByteArray(),StandardCharsets.UTF_8);
        var artifactDirectory=java.nio.file.Path.of("target","acceptance");
        java.nio.file.Files.createDirectories(artifactDirectory);
        java.nio.file.Files.write(artifactDirectory.resolve("report-security.csv"),response.getContentAsByteArray());
        assertThat(csv).contains(a.showtimeId().toString(),b.showtimeId().toString(),"\"'=Phim Việt, \"\"vé\"\"\nDòng hai\"",",0,100000,-100000,")
                .doesNotContain(other.showtimeId().toString(),"email","usageCount","signature");
        assertThat(jdbc.queryForObject("SELECT metadata->>'count' FROM audit_logs WHERE action='REPORT_EXPORTED'",String.class)).isEqualTo("2");
        assertThat(jdbc.queryForObject("SELECT metadata->>'status' FROM audit_logs WHERE action='REPORT_EXPORTED'",String.class)).isEqualTo("GENERATED");
        assertThat(jdbc.queryForObject("SELECT request_id FROM audit_logs WHERE action='REPORT_EXPORTED'",String.class)).isEqualTo("csv-report-test");
        String filtered=new String(mvc.perform(export(manager).param("groupBy","SHOWTIME").param("movieId",movie(a.showtimeId()).toString())).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(),StandardCharsets.UTF_8);
        assertThat(filtered).contains(a.showtimeId().toString()).doesNotContain(b.showtimeId().toString());
        mvc.perform(export(manager).param("cinemaId",cinema(other.showtimeId()).toString())).andExpect(status().isForbidden()).andExpect(header().doesNotExist("Content-Disposition"));
        mvc.perform(export(actor(other.firstUserId(),"CINEMA_MANAGER"))).andExpect(status().isForbidden());
        mvc.perform(export(actor(b.firstUserId(),"CUSTOMER"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/reports/export")).andExpect(status().isUnauthorized());
    }
    @Test void voucherExportUsesPaidSnapshotAndDimensionsWithoutGlobalQuota() throws Exception {
        var a=fixture();var b=fixture();UUID voucher=UUID.randomUUID();
        jdbc.update("INSERT INTO vouchers(id,code,discount_type,discount_value,min_order_amount,usage_count,status,created_at,updated_at) VALUES(?,'CSVSALE','FIXED',20000,0,50,'ACTIVE',now(),now())",voucher);
        var own=booking(a,List.of(a.standardSeatId()),"PAID",90000,10000,voucher);payment(own,90000,MIDNIGHT,"SUCCESS");
        var cross=booking(b,List.of(b.standardSeatId()),"PAID",80000,20000,voucher);payment(cross,80000,MIDNIGHT,"SUCCESS");
        jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES(?,?,now())",a.firstUserId(),cinema(a.showtimeId()));
        String manager=actor(a.firstUserId(),"CINEMA_MANAGER");
        String csv=new String(mvc.perform(get("/api/admin/reports/export").header("Authorization","Bearer "+manager).param("from","2026-10-14").param("to","2026-10-14").param("report","VOUCHERS").param("voucherId",voucher.toString()).param("movieId",movie(a.showtimeId()).toString()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(),StandardCharsets.UTF_8);
        assertThat(csv).contains("\"CSVSALE\",1,1,10000,90000,0,90000,0,0\r\n").doesNotContain("usageCount","usageLimit","occupancy");
    }
    @Test void countAndRowsKeepOneSnapshotWhileRefundCommitsConcurrently() throws Exception {
        var f=fixture();startInPeriod(f.showtimeId());var booking=booking(f,List.of(f.standardSeatId()),"PAID",100000,0,null);
        var paid=payment(booking,100000,MIDNIGHT,"SUCCESS");String admin=actor(f.firstUserId(),"SUPER_ADMIN");
        var worker=Executors.newSingleThreadExecutor();var once=new AtomicBoolean();
        try {
            doAnswer(invocation->{
                if(once.compareAndSet(false,true)) worker.submit(()->new TransactionTemplate(transactions).executeWithoutResult(tx->refund(booking,paid,100000,MIDNIGHT.plusSeconds(60)))).get(5,TimeUnit.SECONDS);
                return invocation.callRealMethod();
            }).when(payments).paid(anySet(),any(),any());
            String first=new String(mvc.perform(export(admin)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(),StandardCharsets.UTF_8);
            String second=new String(mvc.perform(export(admin)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(),StandardCharsets.UTF_8);
            assertThat(first).contains(",100000,0,100000,1,");assertThat(second).contains(",100000,100000,0,1,");
        } finally { worker.shutdownNow(); }
    }
    @Test void acceptsTenThousandRowsAndRejectsTheNextBeforeDownloadHeaders() throws Exception {
        var f=fixture();String admin=actor(f.firstUserId(),"SUPER_ADMIN");
        jdbc.update("UPDATE showtimes SET status='CANCELLED' WHERE id=?",f.showtimeId());
        jdbc.update("INSERT INTO showtimes(id,movie_id,auditorium_id,start_at,end_at,sales_close_at,status,created_at,updated_at) SELECT gen_random_uuid(),movie_id,auditorium_id,?::timestamptz+g*interval '2 seconds',?::timestamptz+g*interval '2 seconds'+interval '1 second',?::timestamptz,'SCHEDULED',now(),now() FROM showtimes CROSS JOIN generate_series(1,10000) g WHERE id=?",at(MIDNIGHT),at(MIDNIGHT),at(MIDNIGHT),f.showtimeId());
        jdbc.update("INSERT INTO showtime_seats(id,showtime_id,seat_id,status,created_at,updated_at) SELECT gen_random_uuid(),s.id,ss.seat_id,'AVAILABLE',now(),now() FROM showtimes s CROSS JOIN showtime_seats ss WHERE s.status='SCHEDULED' AND ss.id=?",f.standardSeatId());
        mvc.perform(export(admin).param("groupBy","SHOWTIME")).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT metadata->>'count' FROM audit_logs WHERE action='REPORT_EXPORTED'",String.class)).isEqualTo("10000");
        UUID extra=UUID.randomUUID();
        jdbc.update("INSERT INTO showtimes(id,movie_id,auditorium_id,start_at,end_at,sales_close_at,status,created_at,updated_at) SELECT ?,movie_id,auditorium_id,?::timestamptz,?::timestamptz,?::timestamptz,'SCHEDULED',now(),now() FROM showtimes WHERE id=?",extra,at(MIDNIGHT.plusSeconds(30000)),at(MIDNIGHT.plusSeconds(30001)),at(MIDNIGHT),f.showtimeId());
        jdbc.update("INSERT INTO showtime_seats(id,showtime_id,seat_id,status,created_at,updated_at) SELECT gen_random_uuid(),?,seat_id,'AVAILABLE',now(),now() FROM showtime_seats WHERE id=?",extra,f.standardSeatId());
        mvc.perform(export(admin).param("groupBy","SHOWTIME")).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("code").value("EXPORT_LIMIT_EXCEEDED")).andExpect(header().doesNotExist("Content-Disposition"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='REPORT_EXPORTED' AND metadata->>'status'='GENERATED'",Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='REPORT_EXPORTED' AND metadata->>'status'='FAILED'",Long.class)).isEqualTo(1);
    }
}
