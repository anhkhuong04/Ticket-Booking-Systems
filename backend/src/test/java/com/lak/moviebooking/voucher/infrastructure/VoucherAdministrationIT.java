package com.lak.moviebooking.voucher.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.lak.moviebooking.booking.application.BookingCheckout;
import com.lak.moviebooking.booking.application.BookingCheckoutCommand;
import com.lak.moviebooking.identity.application.AccessTokenIssuer;
import com.lak.moviebooking.reservation.application.SeatHoldCommand;
import com.lak.moviebooking.reservation.application.SeatHoldManagement;
import com.lak.moviebooking.reservation.infrastructure.SeatHoldManagementIT;
import com.lak.moviebooking.voucher.application.VoucherRedemption;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.ObjectMapper;

@AutoConfigureMockMvc
class VoucherAdministrationIT extends SeatHoldManagementIT {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;
    @Autowired private AccessTokenIssuer tokens;
    @Autowired private ObjectMapper json;
    @Autowired private SeatHoldManagement holds;
    @Autowired private BookingCheckout checkout;
    @Autowired private VoucherRedemption redemption;

    @Test
    void createsNormalizedUniqueCodeAndReturnsServerOwnedUsage() throws Exception {
        String token = actor("SUPER_ADMIN");
        Map<String,Object> body = command(" sale "); body.put("usageCount",999);
        create(token,body).andExpect(status().isOk()).andExpect(jsonPath("code").value("SALE"))
                .andExpect(jsonPath("usageCount").value(0)).andExpect(jsonPath("hasRedemptions").value(false))
                .andExpect(jsonPath("version").value(0));
        create(token,command("Sale")).andExpect(status().isConflict()).andExpect(jsonPath("code").value("VOUCHER_CODE_EXISTS"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM vouchers",Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT scope_type FROM audit_logs WHERE action='VOUCHER_CREATED'",String.class)).isEqualTo("GLOBAL");
        assertThat(jdbc.queryForObject("SELECT metadata::text FROM audit_logs WHERE action='VOUCHER_CREATED'",String.class)).doesNotContain("SALE","999");
    }

    @Test
    void restrictsEveryEndpointToSuperAdmin() throws Exception {
        String admin=actor("SUPER_ADMIN"); UUID id=createId(admin,command("SECURITY"));
        for(String role:List.of("CINEMA_MANAGER","TICKET_STAFF","CUSTOMER")) {
            String token=actor(role);
            mvc.perform(get("/api/admin/vouchers").header("Authorization","Bearer "+token)).andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/vouchers/{id}",id).header("Authorization","Bearer "+token)).andExpect(status().isForbidden());
            create(token,command("DENIED"+role)).andExpect(status().isForbidden());
            update(token,id,command("SECURITY")).andExpect(status().isForbidden());
            setStatus(token,id,0,"INACTIVE").andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/admin/vouchers")).andExpect(status().isUnauthorized());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM vouchers",Integer.class)).isEqualTo(1);
    }

    @Test
    void validatesDiscountWindowCapQuotaAndScopeWithoutPartialWrites() throws Exception {
        String token=actor("SUPER_ADMIN");
        for(var change:List.of(Map.of("discountType","PERCENT","discountValue",101),Map.of("discountValue",0),
                Map.of("maxDiscountAmount",0),Map.of("usageLimit",-1),Map.of("perUserLimit",0),
                Map.of("minOrderAmount",-1),Map.of("startsAt","2026-10-14T00:00:00Z","endsAt","2026-10-13T00:00:00Z"),
                Map.of("status","DRAFT"),Map.of("movieIds",List.of(UUID.randomUUID())))) {
            var body=command("INVALID"); body.putAll(change);
            create(token,body).andExpect(status().is4xxClientError());
        }
        for(int percent:List.of(1,100)) {
            var body=command("PERCENT"+percent); body.put("discountType","PERCENT"); body.put("discountValue",percent);
            create(token,body).andExpect(status().isOk());
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM vouchers",Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='VOUCHER_CREATED'",Integer.class)).isEqualTo(2);
    }

    @Test
    void updatesScopesButNeverCodeAndRejectsStaleVersions() throws Exception {
        var f=fixture(); String token=actor("SUPER_ADMIN"); UUID id=createId(token,command("EDIT"));
        UUID movie=jdbc.queryForObject("SELECT movie_id FROM showtimes WHERE id=?",UUID.class,f.showtimeId());
        UUID cinema=jdbc.queryForObject("SELECT a.cinema_id FROM auditoriums a JOIN showtimes s ON s.auditorium_id=a.id WHERE s.id=?",UUID.class,f.showtimeId());
        var body=command("EDIT"); body.put("movieIds",List.of(movie)); body.put("cinemaIds",List.of(cinema)); body.put("discountValue",20000);
        update(token,id,body).andExpect(status().isOk()).andExpect(jsonPath("version").value(1)).andExpect(jsonPath("movieIds[0]").value(movie.toString()));
        assertThat(jdbc.queryForObject("SELECT metadata->>'beforeDiscountValue' FROM audit_logs WHERE action='VOUCHER_UPDATED'",String.class)).isEqualTo("10000");
        assertThat(jdbc.queryForObject("SELECT metadata->>'afterDiscountValue' FROM audit_logs WHERE action='VOUCHER_UPDATED'",String.class)).isEqualTo("20000");
        assertThat(jdbc.queryForObject("SELECT metadata->>'afterMovieIds' FROM audit_logs WHERE action='VOUCHER_UPDATED'",String.class)).contains(movie.toString());
        update(token,id,body).andExpect(status().isConflict()).andExpect(jsonPath("code").value("VOUCHER_VERSION_CONFLICT"));
        body.put("version",1); body.put("code","CHANGED");
        update(token,id,body).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("code").value("VOUCHER_CODE_IMMUTABLE"));
        setStatus(token,id,1,"INACTIVE").andExpect(status().isOk()).andExpect(jsonPath("version").value(2));
        setStatus(token,id,1,"ACTIVE").andExpect(status().isConflict());
        mvc.perform(get("/api/admin/vouchers/{id}",id).header("Authorization","Bearer "+token)).andExpect(status().isOk()).andExpect(jsonPath("status").value("INACTIVE"));
        assertThat(jdbc.queryForObject("SELECT metadata->>'beforeStatus' FROM audit_logs WHERE action='VOUCHER_STATUS_CHANGED'",String.class)).isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT metadata->>'afterStatus' FROM audit_logs WHERE action='VOUCHER_STATUS_CHANGED'",String.class)).isEqualTo("INACTIVE");
    }

    @Test
    void filtersLiteralCodeStatusAndVietnamDateOverlapWithSafePagination() throws Exception {
        String token=actor("SUPER_ADMIN");
        createId(token,command("FIND_1")); createId(token,command("FINDX1"));
        var dated=command("DATED"); dated.put("startsAt","2026-10-13T17:00:00Z"); dated.put("endsAt","2026-10-14T17:00:00Z");
        createId(token,dated);
        mvc.perform(get("/api/admin/vouchers").header("Authorization","Bearer "+token).param("q","_").param("size","1").param("sort","code,asc"))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(1)).andExpect(jsonPath("content[0].code").value("FIND_1"));
        mvc.perform(get("/api/admin/vouchers").header("Authorization","Bearer "+token).param("q","DATED").param("from","2026-10-13").param("to","2026-10-13"))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(0));
        mvc.perform(get("/api/admin/vouchers").header("Authorization","Bearer "+token).param("q","DATED").param("from","2026-10-14").param("to","2026-10-14"))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(1));
        for(String sort:List.of("code;DROP TABLE vouchers,asc","code,sideways")) mvc.perform(get("/api/admin/vouchers").header("Authorization","Bearer "+token).param("sort",sort)).andExpect(status().is4xxClientError());
        mvc.perform(get("/api/admin/vouchers").header("Authorization","Bearer "+token).param("size","101")).andExpect(status().is4xxClientError());
    }

    @Test
    void redemptionAndRestorationKeepRulesImmutableAndAdvanceVersion() throws Exception {
        var f=fixture(); String token=actor("SUPER_ADMIN"); UUID id=createId(token,command("USED"));
        jdbc.update("INSERT INTO showtime_prices(id,showtime_id,seat_type,price,source,created_at,updated_at) VALUES(?,?,'STANDARD',90000,'SYSTEM_PROFILE',now(),now())",UUID.randomUUID(),f.showtimeId());
        var hold=holds.create(f.firstUserId(),new SeatHoldCommand(f.showtimeId(),List.of(f.standardSeatId()),UUID.randomUUID().toString()));
        var booking=checkout.checkout(f.firstUserId(),new BookingCheckoutCommand(hold.id(),UUID.randomUUID().toString(),"USED"));
        assertThat(jdbc.queryForObject("SELECT version FROM vouchers WHERE id=?",Long.class,id)).isEqualTo(1);
        setStatus(token,id,0,"INACTIVE").andExpect(status().isConflict()).andExpect(jsonPath("code").value("VOUCHER_VERSION_CONFLICT"));
        var changed=command("USED"); changed.put("version",1); changed.put("discountValue",20000);
        update(token,id,changed).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("code").value("VOUCHER_RULES_IMMUTABLE"));
        changed.put("discountValue",10000); changed.put("usageLimit",20);
        update(token,id,changed).andExpect(status().isOk()).andExpect(jsonPath("version").value(2));
        changed.put("version",2); changed.put("usageLimit",1);
        update(token,id,changed).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("code").value("VOUCHER_QUOTA_INVALID"));
        assertThat(jdbc.queryForObject("SELECT usage_count FROM vouchers WHERE id=?",Integer.class,id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT discount_amount FROM bookings WHERE id=?",Long.class,booking.id())).isEqualTo(10000);
        assertThat(jdbc.queryForObject("SELECT discount_amount FROM voucher_redemptions WHERE booking_id=?",Long.class,booking.id())).isEqualTo(10000);
        redemption.restoreForRefund(booking.id(),Instant.now());
        assertThat(jdbc.queryForObject("SELECT version FROM vouchers WHERE id=?",Long.class,id)).isEqualTo(3);
        changed.put("version",3); changed.put("discountValue",20000);
        update(token,id,changed).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("code").value("VOUCHER_RULES_IMMUTABLE"));
        changed.put("discountValue",10000); changed.put("usageLimit",null);
        update(token,id,changed).andExpect(status().isOk()).andExpect(jsonPath("hasRedemptions").value(true));
        changed.put("version",4); changed.put("usageLimit",25);
        update(token,id,changed).andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("code").value("VOUCHER_QUOTA_INVALID"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE action='VOUCHER_UPDATED' AND scope_type='GLOBAL'",Long.class)).isEqualTo(2);
    }

    private Map<String,Object> command(String code) {
        var body=new LinkedHashMap<String,Object>();
        body.put("code",code); body.put("discountType","FIXED"); body.put("discountValue",10000); body.put("minOrderAmount",0);
        body.put("maxDiscountAmount",null); body.put("startsAt",null); body.put("endsAt",null);
        body.put("usageLimit",10); body.put("perUserLimit",1); body.put("status","ACTIVE");
        body.put("movieIds",List.of()); body.put("cinemaIds",List.of()); body.put("version",0);
        return body;
    }
    private String actor(String role) {
        UUID id=fixture().firstUserId();
        jdbc.update("INSERT INTO user_roles(user_id,role_id,assigned_at) SELECT ?,id,now() FROM roles WHERE code=? ON CONFLICT DO NOTHING",id,role);
        return tokens.issue(id,Set.of(role),Instant.now());
    }
    private ResultActions create(String token,Map<String,Object> body) throws Exception {
        return mvc.perform(post("/api/admin/vouchers").header("Authorization","Bearer "+token).contentType("application/json").content(json.writeValueAsString(body)));
    }
    private UUID createId(String token,Map<String,Object> body) throws Exception {
        return UUID.fromString(json.readTree(create(token,body).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asText());
    }
    private ResultActions update(String token,UUID id,Map<String,Object> body) throws Exception {
        return mvc.perform(put("/api/admin/vouchers/{id}",id).header("Authorization","Bearer "+token).contentType("application/json").content(json.writeValueAsString(body)));
    }
    private ResultActions setStatus(String token,UUID id,long version,String value) throws Exception {
        return mvc.perform(put("/api/admin/vouchers/{id}/status",id).header("Authorization","Bearer "+token).contentType("application/json").content(json.writeValueAsString(Map.of("version",version,"status",value))));
    }
}
