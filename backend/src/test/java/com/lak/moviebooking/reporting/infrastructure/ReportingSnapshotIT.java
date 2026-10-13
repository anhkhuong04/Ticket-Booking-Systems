package com.lak.moviebooking.reporting.infrastructure;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import com.lak.moviebooking.payment.application.PaymentReportingQuery;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class ReportingSnapshotIT extends ReportingTestSupport {
    @MockitoSpyBean private PaymentReportingQuery payments;
    @Autowired private PlatformTransactionManager transactions;
    @Test void keepsOneSnapshotAcrossSourcePortsWhileRefundCommitsConcurrently() throws Exception {
        var f=fixture();startInPeriod(f.showtimeId());
        var booking=booking(f,List.of(f.standardSeatId()),"PAID",100000,0,null);
        var paid=payment(booking,100000,MIDNIGHT,"SUCCESS");String admin=actor(f.firstUserId(),"SUPER_ADMIN");
        var worker=Executors.newSingleThreadExecutor();var once=new AtomicBoolean();
        try {
            doAnswer(invocation->{
                if(once.compareAndSet(false,true)) worker.submit(()->new TransactionTemplate(transactions).executeWithoutResult(tx->{ refund(booking,paid,100000,MIDNIGHT.plusSeconds(60));jdbc.update("UPDATE bookings SET status='CANCELLED' WHERE id=?",booking); })).get(5,TimeUnit.SECONDS);
                return invocation.callRealMethod();
            }).when(payments).paid(anySet(),any(),any());
            mvc.perform(get("/api/admin/reports/breakdown").header("Authorization","Bearer "+admin).param("from","2026-10-14").param("to","2026-10-14"))
                    .andExpect(status().isOk()).andExpect(jsonPath("totals.netRevenue").value(100000)).andExpect(jsonPath("content[0].netRevenue").value(100000));
            mvc.perform(get("/api/admin/reports/breakdown").header("Authorization","Bearer "+admin).param("from","2026-10-14").param("to","2026-10-14"))
                    .andExpect(status().isOk()).andExpect(jsonPath("totals.netRevenue").value(0));
        } finally { worker.shutdownNow(); }
    }
}
