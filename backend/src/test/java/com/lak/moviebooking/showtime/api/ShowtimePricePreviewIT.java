package com.lak.moviebooking.showtime.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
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
class ShowtimePricePreviewIT extends SeatHoldManagementIT {
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired AccessTokenIssuer tokens;

    @Test void previewUsesServerResolverAndWritesNothingWhileCheckingCinemaScope() throws Exception {
        var f=fixture(); var other=fixture();
        UUID room=jdbc.queryForObject("SELECT auditorium_id FROM showtimes WHERE id=?",UUID.class,f.showtimeId());
        UUID cinema=jdbc.queryForObject("SELECT cinema_id FROM auditoriums WHERE id=?",UUID.class,room);
        UUID movie=jdbc.queryForObject("SELECT movie_id FROM showtimes WHERE id=?",UUID.class,f.showtimeId());
        jdbc.update("INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,now() FROM roles WHERE code='CINEMA_MANAGER'",f.firstUserId());
        jdbc.update("INSERT INTO staff_cinema_assignments(user_id,cinema_id,assigned_at) VALUES(?,?,now())",f.firstUserId(),cinema);
        String token=tokens.issue(f.firstUserId(),Set.of("CINEMA_MANAGER"),Instant.now());
        long count=jdbc.queryForObject("SELECT count(*) FROM showtimes",Long.class);
        String body="""
                {"movieId":"%s","auditoriumId":"%s","startAt":"%s","priceOverrides":{"STANDARD":123456,"COUPLE":234567}}
                """.formatted(movie,room,Instant.now().plusSeconds(86400));
        mvc.perform(post("/api/admin/showtimes/preview").header("Authorization","Bearer "+token).contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.prices[?(@.seatType == 'STANDARD')].amount").value(123456))
                .andExpect(jsonPath("$.prices[?(@.seatType == 'STANDARD')].source").value("SHOWTIME_OVERRIDE"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM showtimes",Long.class)).isEqualTo(count);
        String cross=body.replace(room.toString(),jdbc.queryForObject("SELECT auditorium_id FROM showtimes WHERE id=?",UUID.class,other.showtimeId()).toString());
        mvc.perform(post("/api/admin/showtimes/preview").header("Authorization","Bearer "+token).contentType("application/json").content(cross)).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/showtimes/preview").header("Authorization","Bearer "+token).contentType("application/json").content(body.replace("123456","-1"))).andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/api/admin/pricing-catalog").param("cinemaId",cinema.toString()).header("Authorization","Bearer "+token)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/pricing-catalog").param("cinemaId",UUID.randomUUID().toString()).header("Authorization","Bearer "+token)).andExpect(status().isForbidden());
    }
}
