package com.lak.moviebooking.booking.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.lak.moviebooking.booking.application.BookingCheckout;
import com.lak.moviebooking.booking.application.BookingCheckoutCommand;
import com.lak.moviebooking.common.application.error.ApplicationException;
import com.lak.moviebooking.identity.application.AccessTokenIssuer;
import com.lak.moviebooking.reservation.application.SeatHoldCommand;
import com.lak.moviebooking.reservation.application.SeatHoldManagement;
import com.lak.moviebooking.reservation.application.SeatHoldView;
import com.lak.moviebooking.reservation.infrastructure.SeatHoldManagementIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@AutoConfigureMockMvc
class BookingVoucherPreviewIT extends SeatHoldManagementIT {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private SeatHoldManagement holds;
    @Autowired private BookingCheckout checkout;
    @Autowired private AccessTokenIssuer tokens;
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @Test
    void previewsServerMoneyWithoutConsumingQuotaOrExtendingTheHold() throws Exception {
        Fixture f = pricedFixture(); UUID voucher = voucher(10_000);
        SeatHoldView hold = hold(f);
        for (int i=0; i<2; i++) mvc.perform(post("/api/bookings/voucher-preview")
                .header("Authorization", "Bearer " + customer(f.firstUserId())).contentType("application/json")
                .content(json.writeValueAsString(Map.of("holdId",hold.id(),"voucherCode"," preview ", "subtotal",1,"cinemaId",UUID.randomUUID()))))
                .andExpect(status().isOk()).andExpect(jsonPath("voucherCode").value("PREVIEW"))
                .andExpect(jsonPath("subtotal").value(90_000)).andExpect(jsonPath("discountAmount").value(10_000))
                .andExpect(jsonPath("totalAmount").value(80_000));
        assertThat(jdbc.queryForObject("SELECT usage_count FROM vouchers WHERE id=?", Integer.class, voucher)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM bookings", Long.class)).isZero();
        assertThat(holds.find(f.firstUserId(),hold.id()).expiresAt()).isEqualTo(hold.expiresAt());
    }

    @Test
    void checksOwnershipAuthenticationAndExpiry() throws Exception {
        Fixture f = pricedFixture(); voucher(10_000); SeatHoldView hold = hold(f);
        String body=json.writeValueAsString(Map.of("holdId",hold.id(),"voucherCode","PREVIEW"));
        mvc.perform(post("/api/bookings/voucher-preview").contentType("application/json").content(body)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/bookings/voucher-preview").header("Authorization","Bearer "+customer(f.secondUserId()))
                .contentType("application/json").content(body)).andExpect(status().isForbidden());
        expireHold(hold.id());
        mvc.perform(post("/api/bookings/voucher-preview").header("Authorization","Bearer "+customer(f.firstUserId()))
                .contentType("application/json").content(body)).andExpect(status().isGone());
    }

    @Test
    void rechecksQuotaAfterPreviewAndRollsBackFailedCheckout() throws Exception {
        Fixture f=pricedFixture(); UUID voucher=voucher(10_000); SeatHoldView hold=hold(f);
        mvc.perform(post("/api/bookings/voucher-preview").header("Authorization","Bearer "+customer(f.firstUserId()))
                .contentType("application/json").content(json.writeValueAsString(Map.of("holdId",hold.id(),"voucherCode","PREVIEW"))))
                .andExpect(status().isOk());
        jdbc.update("UPDATE vouchers SET usage_count=1 WHERE id=?",voucher);
        assertThatThrownBy(() -> checkout.checkout(f.firstUserId(),new BookingCheckoutCommand(hold.id(),"quota-race","PREVIEW")))
                .isInstanceOf(ApplicationException.class).extracting(e -> ((ApplicationException)e).code()).isEqualTo("VOUCHER_USAGE_LIMIT_REACHED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM bookings",Long.class)).isZero();
        assertThat(holds.find(f.firstUserId(),hold.id()).status()).isEqualTo("ACTIVE");
    }

    @Test
    void validatesMovieAndCinemaScopeInCheckoutAndNeverCreatesAZeroTotalBooking() {
        assertThat(jdbc.queryForList("SELECT table_name FROM information_schema.tables WHERE table_schema='public'",String.class))
                .contains("voucher_movies","voucher_cinemas");
        Fixture f=pricedFixture(), other=pricedFixture(); UUID voucher=voucher(10_000); SeatHoldView hold=hold(f);
        UUID otherMovie=jdbc.queryForObject("SELECT movie_id FROM showtimes WHERE id=?",UUID.class,other.showtimeId());
        jdbc.update("INSERT INTO voucher_movies(voucher_id,movie_id) VALUES(?,?)",voucher,otherMovie);
        assertThatThrownBy(() -> checkout.checkout(f.firstUserId(),new BookingCheckoutCommand(hold.id(),"bad-scope","PREVIEW")))
                .isInstanceOf(ApplicationException.class).extracting(e -> ((ApplicationException)e).code()).isEqualTo("VOUCHER_NOT_APPLICABLE");
        jdbc.update("DELETE FROM voucher_movies WHERE voucher_id=?",voucher);
        UUID cinema=jdbc.queryForObject("SELECT cinema_id FROM auditoriums a JOIN showtimes s ON s.auditorium_id=a.id WHERE s.id=?",UUID.class,other.showtimeId());
        jdbc.update("INSERT INTO voucher_cinemas(voucher_id,cinema_id) VALUES(?,?)",voucher,cinema);
        assertThatThrownBy(() -> checkout.checkout(f.firstUserId(),new BookingCheckoutCommand(hold.id(),"bad-cinema","PREVIEW")))
                .isInstanceOf(ApplicationException.class).extracting(e -> ((ApplicationException)e).code()).isEqualTo("VOUCHER_NOT_APPLICABLE");
        jdbc.update("DELETE FROM voucher_cinemas WHERE voucher_id=?",voucher);
        jdbc.update("UPDATE vouchers SET discount_value=90000 WHERE id=?",voucher);
        assertThatThrownBy(() -> checkout.checkout(f.firstUserId(),new BookingCheckoutCommand(hold.id(),"zero-total","PREVIEW")))
                .isInstanceOf(ApplicationException.class).extracting(e -> ((ApplicationException)e).code()).isEqualTo("VOUCHER_ZERO_TOTAL_UNSUPPORTED");
        assertThat(jdbc.queryForObject("SELECT usage_count FROM vouchers WHERE id=?",Integer.class,voucher)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM voucher_redemptions",Long.class)).isZero();
    }

    @Test
    void acceptsMatchingMovieAndCinemaFromEachAllowedSetInPreviewAndCheckout() throws Exception {
        Fixture f=pricedFixture(), other=pricedFixture(); UUID voucher=voucher(10_000); SeatHoldView hold=hold(f);
        for(Fixture allowed:List.of(f,other)) {
            UUID movie=jdbc.queryForObject("SELECT movie_id FROM showtimes WHERE id=?",UUID.class,allowed.showtimeId());
            UUID cinema=jdbc.queryForObject("SELECT cinema_id FROM auditoriums a JOIN showtimes s ON s.auditorium_id=a.id WHERE s.id=?",UUID.class,allowed.showtimeId());
            jdbc.update("INSERT INTO voucher_movies(voucher_id,movie_id) VALUES(?,?)",voucher,movie);
            jdbc.update("INSERT INTO voucher_cinemas(voucher_id,cinema_id) VALUES(?,?)",voucher,cinema);
        }
        mvc.perform(post("/api/bookings/voucher-preview").header("Authorization","Bearer "+customer(f.firstUserId()))
                .contentType("application/json").content(json.writeValueAsString(Map.of("holdId",hold.id(),"voucherCode","PREVIEW"))))
                .andExpect(status().isOk()).andExpect(jsonPath("discountAmount").value(10_000));
        assertThat(checkout.checkout(f.firstUserId(),new BookingCheckoutCommand(hold.id(),"matching-scope","PREVIEW")).discountAmount()).isEqualTo(10_000);
    }

    private String customer(UUID user) {
        jdbc.update("INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,now() FROM roles WHERE code='CUSTOMER' ON CONFLICT DO NOTHING",user);
        return tokens.issue(user,Set.of("CUSTOMER"),Instant.now());
    }
    private Fixture pricedFixture() {
        Fixture f=fixture();
        jdbc.update("INSERT INTO showtime_prices(id,showtime_id,seat_type,price,source,created_at,updated_at) VALUES(?,?,'STANDARD',90000,'SYSTEM_PROFILE',now(),now())",UUID.randomUUID(),f.showtimeId());
        return f;
    }
    private SeatHoldView hold(Fixture f) { return holds.create(f.firstUserId(),new SeatHoldCommand(f.showtimeId(),List.of(f.standardSeatId()),UUID.randomUUID().toString())); }
    private UUID voucher(long discount) {
        UUID id=UUID.randomUUID();
        jdbc.update("INSERT INTO vouchers(id,code,discount_type,discount_value,min_order_amount,usage_limit,per_user_limit,starts_at,ends_at,status,created_at,updated_at) VALUES(?,'PREVIEW','FIXED',?,0,1,1,now()-interval '1 hour',now()+interval '1 day','ACTIVE',now(),now())",id,discount);
        return id;
    }
}
