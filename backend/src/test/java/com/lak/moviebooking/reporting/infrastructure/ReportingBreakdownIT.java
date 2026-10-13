package com.lak.moviebooking.reporting.infrastructure;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReportingBreakdownIT extends ReportingTestSupport {
    @Test void preservesRefundOnlyCapacityOnlyGroupsAndTotalsAcrossPages() throws Exception {
        var a=fixture(); var b=fixture(); var cancelled=fixture();var capacityOnly=fixture();
        startInPeriod(a.showtimeId());startInPeriod(b.showtimeId());startInPeriod(cancelled.showtimeId());startInPeriod(capacityOnly.showtimeId());
        jdbc.update("UPDATE showtimes SET status='CANCELLED' WHERE id=?",cancelled.showtimeId());
        jdbc.update("UPDATE showtime_seats SET status='SOLD' WHERE showtime_id=?",a.showtimeId());
        jdbc.update("UPDATE showtime_seats SET status='BLOCKED' WHERE id=?",b.standardSeatId());
        var paid=booking(a,List.of(a.standardSeatId(),a.coupleSeatOneId(),a.coupleSeatTwoId()),"PAID",90000,0,null);
        payment(paid,90000,null,"FAILED");payment(paid,90000,MIDNIGHT,"SUCCESS");
        var old=booking(b,List.of(b.standardSeatId()),"CANCELLED",100000,0,null);
        var oldPayment=payment(old,100000,MIDNIGHT.minusSeconds(1),"SUCCESS");refund(old,oldPayment,100000,MIDNIGHT.plusSeconds(1));
        String admin=actor(a.firstUserId(),"SUPER_ADMIN");
        for(int page=0;page<3;page++) mvc.perform(get("/api/admin/reports/breakdown").header("Authorization","Bearer "+admin).param("from","2026-10-14").param("to","2026-10-14").param("groupBy","SHOWTIME").param("size","1").param("page",Integer.toString(page)))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(3)).andExpect(jsonPath("content.length()").value(1))
                .andExpect(jsonPath("totals.grossRevenue").value(90000)).andExpect(jsonPath("totals.refundedAmount").value(100000)).andExpect(jsonPath("totals.netRevenue").value(-10000))
                .andExpect(jsonPath("totals.bookings").value(1)).andExpect(jsonPath("totals.seatsSold").value(3)).andExpect(jsonPath("totals.capacity").value(8)).andExpect(jsonPath("totals.occupancyPercent").value(37));
        for(String group:List.of("MOVIE","CINEMA")) mvc.perform(get("/api/admin/reports/breakdown").header("Authorization","Bearer "+admin).param("from","2026-10-14").param("to","2026-10-14").param("groupBy",group).param("sort","key,desc").param("size","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(3)).andExpect(jsonPath("totals.netRevenue").value(-10000)).andExpect(jsonPath("totals.capacity").value(8));
        mvc.perform(get("/api/admin/reports/breakdown").header("Authorization","Bearer "+admin).param("from","2026-10-12").param("to","2026-10-14").param("groupBy","DAY"))
                .andExpect(status().isOk()).andExpect(jsonPath("content.length()").value(3)).andExpect(jsonPath("content[0].key").value("2026-10-12")).andExpect(jsonPath("content[0].netRevenue").value(0)).andExpect(jsonPath("content[2].grossRevenue").value(90000));
    }
    @Test void suppliesOnlyMovieLabelsFromAuthorizedCinemaHistory() throws Exception {
        var a=fixture();var b=fixture();
        jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES(?,?,now())",a.firstUserId(),cinema(a.showtimeId()));
        String manager=actor(a.firstUserId(),"CINEMA_MANAGER");
        mvc.perform(get("/api/admin/reports/movies").header("Authorization","Bearer "+manager))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(1)).andExpect(jsonPath("content[0].id").value(movie(a.showtimeId()).toString())).andExpect(jsonPath("content[0].director").doesNotExist());
        mvc.perform(get("/api/admin/reports/movies").header("Authorization","Bearer "+manager).param("cinemaId",cinema(b.showtimeId()).toString())).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/reports/movies").header("Authorization","Bearer "+actor(b.firstUserId(),"CINEMA_MANAGER"))).andExpect(status().isForbidden());
    }
    @Test void appliesMovieCinemaScopeAndRejectsInvalidFilters() throws Exception {
        var a=fixture();var b=fixture();startInPeriod(a.showtimeId());startInPeriod(b.showtimeId());
        jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES(?,?,now())",a.firstUserId(),cinema(a.showtimeId()));
        String manager=actor(a.firstUserId(),"CINEMA_MANAGER");
        mvc.perform(get("/api/admin/reports/breakdown").header("Authorization","Bearer "+manager).param("from","2026-10-14").param("to","2026-10-14").param("groupBy","MOVIE").param("movieId",movie(b.showtimeId()).toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(0)).andExpect(jsonPath("totals.capacity").value(0)).andExpect(jsonPath("totals.occupancyPercent").isEmpty());
        mvc.perform(get("/api/admin/reports/breakdown").header("Authorization","Bearer "+manager).param("from","2026-10-14").param("to","2026-10-14").param("cinemaId",cinema(b.showtimeId()).toString())).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/reports/breakdown").header("Authorization","Bearer "+manager).param("from","2026-01-01").param("to","2027-01-03")).andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/api/admin/reports/breakdown").header("Authorization","Bearer "+manager).param("from","2026-10-14").param("to","2026-10-14").param("sort","key,drop-table")).andExpect(status().isUnprocessableEntity());
    }
}
