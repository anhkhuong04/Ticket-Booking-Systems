package com.lak.moviebooking.operations.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.identity.application.AccessTokenIssuer;
import com.lak.moviebooking.reservation.infrastructure.SeatHoldManagementIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class OperationsSearchIT extends SeatHoldManagementIT {
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired AccessTokenIssuer tokens;
    private String actor(UUID id,String role) {
        jdbc.update("INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,now() FROM roles WHERE code=? ON CONFLICT DO NOTHING",id,role);
        return tokens.issue(id,Set.of(role),Instant.now());
    }
    @Test void pagesBeyondTheLegacy200RowLimitAndValidatesBounds() throws Exception {
        var fixture=fixture();String token=actor(fixture.firstUserId(),"SUPER_ADMIN");
        jdbc.update("INSERT INTO users(id,password_hash,full_name,status,created_at,updated_at) SELECT gen_random_uuid(),'test-hash','page-fixture-'||n,'ACTIVE',now(),now() FROM generate_series(1,221) n");
        mvc.perform(get("/api/admin/users/search").header("Authorization","Bearer "+token).param("q","page-fixture-").param("size","20").param("page","11"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(221)).andExpect(jsonPath("$.totalPages").value(12)).andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(get("/api/admin/users/search").header("Authorization","Bearer "+token).param("size","101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/users/search").header("Authorization","Bearer "+token).param("page","-1")).andExpect(status().isBadRequest());
    }
    @Test void managerGetsSchedulingMoviesWithoutCatalogOrIdentityAdministration() throws Exception {
        var fixture=fixture();String manager=actor(fixture.firstUserId(),"CINEMA_MANAGER");
        UUID own=cinema(fixture.showtimeId());
        jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES(?,?,now())",fixture.firstUserId(),own);
        mvc.perform(get("/api/admin/showtimes/movies").header("Authorization","Bearer "+manager)).andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(get("/api/admin/movies").header("Authorization","Bearer "+manager)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/users/search").header("Authorization","Bearer "+manager)).andExpect(status().isForbidden());
        var other=fixture();
        for(String kind:new String[]{"bookings","payments","refunds"}) {
            mvc.perform(get("/api/admin/"+kind+"/search").header("Authorization","Bearer "+manager).param("cinemaId",cinema(other.showtimeId()).toString())).andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/"+kind+"/search").header("Authorization","Bearer "+manager)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        }
    }
    @Test void unassignedManagerCannotReadSchedulingOrOperationalData() throws Exception {
        var f=fixture();String manager=actor(f.firstUserId(),"CINEMA_MANAGER");
        mvc.perform(get("/api/admin/showtimes/movies").header("Authorization","Bearer "+manager)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/bookings/search").header("Authorization","Bearer "+manager)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/payments/search")).andExpect(status().isUnauthorized());
    }
    @Test void restrictsBothRowsAndCountsToTheAssignedCinema() throws Exception {
        var own=fixture();var other=fixture();
        booking(own,"OWN-SEARCH");booking(other,"CROSS-SEARCH");
        String manager=actor(own.firstUserId(),"CINEMA_MANAGER");
        jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES(?,?,now())",own.firstUserId(),cinema(own.showtimeId()));
        mvc.perform(get("/api/admin/bookings/search").header("Authorization","Bearer "+manager))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].bookingCode").value("OWN-SEARCH"));
        mvc.perform(get("/api/admin/bookings/search").header("Authorization","Bearer "+manager).param("q","CROSS"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/admin/booking-details").header("Authorization","Bearer "+manager).param("bookingCode","OWN-SEARCH"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.booking.bookingCode").value("OWN-SEARCH"))
                .andExpect(jsonPath("$.subtotal").value(90000)).andExpect(jsonPath("$.ticketStatuses").isArray())
                .andExpect(jsonPath("$.qrPayload").doesNotExist()).andExpect(jsonPath("$.providerPayload").doesNotExist());
        mvc.perform(get("/api/admin/booking-details").header("Authorization","Bearer "+manager).param("bookingCode","CROSS-SEARCH"))
                .andExpect(status().isNotFound());
    }
    private void booking(Fixture f,String code) {
        UUID hold=UUID.randomUUID();
        jdbc.update("INSERT INTO seat_holds(id,user_id,showtime_id,status,expires_at,hard_expires_at,created_at,updated_at) VALUES(?,?,?,'CONSUMED',now()+interval '5 minutes',now()+interval '7 minutes',now(),now())",hold,f.firstUserId(),f.showtimeId());
        jdbc.update("INSERT INTO bookings(id,booking_code,user_id,showtime_id,hold_id,subtotal,discount_amount,total_amount,status,payment_deadline,hard_deadline,created_at,updated_at) VALUES(?,?,?,?,?,90000,0,90000,'PENDING_PAYMENT',now()+interval '5 minutes',now()+interval '7 minutes',now(),now())",UUID.randomUUID(),code,f.firstUserId(),f.showtimeId(),hold);
    }
    @Test void retryFindsAnOldRefundBeyondTheLegacy200Rows() throws Exception {
        var f=fixture();String admin=actor(f.firstUserId(),"SUPER_ADMIN");
        jdbc.update("""
                WITH holds AS (
                  INSERT INTO seat_holds(id,user_id,showtime_id,status,expires_at,hard_expires_at,created_at,updated_at)
                  SELECT gen_random_uuid(),?,?,'CONSUMED',now()+interval '5 minutes',now()+interval '7 minutes',now(),now() FROM generate_series(1,201) RETURNING id
                ) INSERT INTO bookings(id,booking_code,user_id,showtime_id,hold_id,subtotal,discount_amount,total_amount,status,payment_deadline,hard_deadline,created_at,updated_at)
                  SELECT gen_random_uuid(),'RETRY-PAGE-'||row_number() OVER (),?,?,id,90000,0,90000,'REFUND_PENDING',now()+interval '5 minutes',now()+interval '7 minutes',now(),now() FROM holds
                """,f.firstUserId(),f.showtimeId(),f.firstUserId(),f.showtimeId());
        jdbc.update("""
                INSERT INTO payments(id,booking_id,provider,provider_transaction_id,amount,currency,status,paid_at,expires_at,created_at,updated_at)
                SELECT gen_random_uuid(),id,'VNPAY',booking_code,90000,'VND','SUCCESS',now(),now()+interval '5 minutes',now(),now() FROM bookings WHERE booking_code LIKE 'RETRY-PAGE-%'
                """);
        jdbc.update("""
                INSERT INTO refunds(id,booking_id,payment_id,provider,amount,reason,status,attempt_count,next_attempt_at,requested_at,created_at,updated_at)
                SELECT gen_random_uuid(),b.id,p.id,'VNPAY',90000,'TEST','REFUND_FAILED',1,now(),now()+substring(b.booking_code from 12)::int*interval '1 second',now(),now()
                FROM bookings b JOIN payments p ON p.booking_id=b.id WHERE b.booking_code LIKE 'RETRY-PAGE-%'
                """);
        UUID oldest=jdbc.queryForObject("SELECT r.id FROM refunds r JOIN bookings b ON b.id=r.booking_id WHERE b.booking_code='RETRY-PAGE-1'",UUID.class);
        mvc.perform(get("/api/admin/refunds/search").header("Authorization","Bearer "+admin).param("page","10").param("size","20").param("q","RETRY-PAGE-"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(201)).andExpect(jsonPath("$.content[0].id").value(oldest.toString()));
        mvc.perform(post("/api/admin/refunds/{id}/retry",oldest).header("Authorization","Bearer "+admin)).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT status FROM refunds WHERE id=?",String.class,oldest)).isEqualTo("REQUESTED");
    }
    private UUID cinema(UUID showtime){return jdbc.queryForObject("SELECT a.cinema_id FROM showtimes s JOIN auditoriums a ON a.id=s.auditorium_id WHERE s.id=?",UUID.class,showtime);}
}
